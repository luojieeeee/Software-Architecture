CREATE TABLE t_mbr_card (
    member_id BIGINT NOT NULL,
    source_biz_no VARCHAR(64) NOT NULL,
    opened_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(member_id),
    CONSTRAINT fk_mbr_card_member FOREIGN KEY(member_id) REFERENCES t_mbr_member(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='储值办卡身份';

CREATE TABLE t_mbr_recharge_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    biz_no VARCHAR(64) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(id),
    UNIQUE KEY uk_member_recharge(member_id, biz_no),
    CONSTRAINT chk_recharge_positive CHECK(amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成功充值订单及幂等凭证';

CREATE TABLE t_mbr_consumption (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    payment_no VARCHAR(32) NOT NULL,
    appointment_no VARCHAR(32) NOT NULL,
    store_id BIGINT NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    pay_type TINYINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    earned_points INT NOT NULL,
    account_settled TINYINT NOT NULL DEFAULT 1 COMMENT '历史纯模拟支付为0',
    refunded TINYINT NOT NULL DEFAULT 0,
    refunded_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(id),
    UNIQUE KEY uk_consumption_payment(payment_no),
    KEY idx_consumption_member_time(member_id, created_at, id),
    CONSTRAINT chk_consumption_amount CHECK(amount >= 0 AND earned_points >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='各支付方式的消费及退款凭证';

CREATE TABLE t_que_service_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    service_id BIGINT NULL,
    service_name VARCHAR(100) NOT NULL,
    original_amount DECIMAL(12,2) NULL,
    started_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6) NULL,
    PRIMARY KEY(id),
    UNIQUE KEY uk_service_ticket(ticket_id),
    KEY idx_service_started(started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='实际服务项目及起止记录';

ALTER TABLE t_ap_appointment
    ADD COLUMN original_amount DECIMAL(12,2) NULL COMMENT '预约原价快照',
    ADD COLUMN discount_rate DECIMAL(4,2) NOT NULL DEFAULT 1.00 COMMENT '预约锁定折扣',
    ADD COLUMN membership_type TINYINT NOT NULL DEFAULT 0 COMMENT '预约时身份 0普通 1超级',
    ADD COLUMN service_name VARCHAR(100) NULL COMMENT '项目名称快照',
    ADD COLUMN store_name VARCHAR(100) NULL COMMENT '门店名称快照',
    ADD COLUMN barber_name VARCHAR(100) NULL COMMENT '技师姓名快照',
    MODIFY COLUMN status TINYINT NOT NULL DEFAULT 0 COMMENT '0待确认 1已确认 2服务中 3已完成 4取消 5爽约 6服务结束待支付',
    MODIFY COLUMN pay_amount DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '预约应付金额';

ALTER TABLE t_apt_payment_order
    MODIFY COLUMN pay_type TINYINT NOT NULL DEFAULT 2 COMMENT '1余额 2模拟在线 3到店付款',
    MODIFY COLUMN status TINYINT NOT NULL DEFAULT 1 COMMENT '1待支付 2已支付 3退款中 4已退款 5失败 6关闭',
    ADD COLUMN active_appointment_id BIGINT GENERATED ALWAYS AS (CASE WHEN deleted=0 THEN appointment_id ELSE NULL END) STORED,
    ADD UNIQUE KEY uk_payment_appointment(active_appointment_id);

-- 旧预约保留当时应付，禁止按现行会员价重算历史。
UPDATE t_ap_appointment a
LEFT JOIN t_sv_service_item s ON s.id=a.service_id
LEFT JOIN t_st_store st ON st.id=a.store_id
LEFT JOIN t_br_barber b ON b.id=a.barber_id
SET a.original_amount=a.pay_amount, a.service_name=COALESCE(s.name, '历史服务项目'),
    a.store_name=st.name, a.barber_name=b.name;

INSERT INTO t_mbr_card(member_id, source_biz_no, opened_at)
SELECT a.member_id, 'LEGACY-RECHARGE', COALESCE(MIN(l.created_at), NOW(6))
FROM t_mbr_account a LEFT JOIN t_mbr_balance_log l ON l.member_id=a.member_id AND l.biz_type=1
WHERE a.balance>0 OR l.id IS NOT NULL GROUP BY a.member_id;

INSERT INTO t_mbr_recharge_order(member_id, biz_no, amount, created_at)
SELECT member_id, biz_no, SUM(amount), COALESCE(MIN(created_at), NOW(6))
FROM t_mbr_balance_log WHERE biz_type=1 AND biz_no IS NOT NULL AND biz_no<>'' GROUP BY member_id, biz_no;

-- 旧模拟支付未执行账户结算。补留消费凭证，旧记录积分为零。
INSERT INTO t_mbr_consumption(member_id, payment_no, appointment_no, store_id, service_name,
    pay_type, amount, earned_points, account_settled, refunded, refunded_at, created_at)
SELECT a.member_id, p.payment_no, a.appointment_no, a.store_id, a.service_name,
    p.pay_type, p.amount, 0, 0, p.status=4, CASE WHEN p.status=4 THEN COALESCE(p.updated_at,NOW(6)) END,
    COALESCE(p.paid_at,p.created_at,NOW(6))
FROM t_apt_payment_order p JOIN t_ap_appointment a ON a.id=p.appointment_id
WHERE p.deleted=0 AND p.status IN (2,4);

UPDATE t_ap_appointment a JOIN t_apt_payment_order p ON p.appointment_id=a.id AND p.deleted=0
SET a.status=6 WHERE a.deleted=0 AND a.status=3 AND p.status IN (1,5);

UPDATE t_apt_payment_order p JOIN t_ap_appointment a ON a.id=p.appointment_id
SET p.status=6 WHERE p.deleted=0 AND a.status IN (4,5) AND p.status IN (1,5);

INSERT INTO t_que_service_record(ticket_id, service_id, service_name, original_amount, started_at, finished_at)
SELECT q.id, a.service_id, COALESCE(a.service_name,'历史现场服务'), a.original_amount,
    q.service_started_at, CASE WHEN q.status=4 THEN q.updated_at END
FROM t_que_ticket q LEFT JOIN t_ap_appointment a ON a.appointment_no=q.appointment_no COLLATE utf8mb4_unicode_ci
WHERE q.deleted=0 AND q.service_started_at IS NOT NULL;
