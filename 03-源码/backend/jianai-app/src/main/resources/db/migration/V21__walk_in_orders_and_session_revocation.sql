ALTER TABLE t_ap_appointment
    MODIFY member_id BIGINT NULL COMMENT '会员档案，匿名现场订单可空',
    ADD order_source TINYINT NOT NULL DEFAULT 0 COMMENT '0预约 1现场服务',
    ADD ticket_id BIGINT NULL COMMENT '现场服务关联票号',
    ADD review_token VARCHAR(32) NULL COMMENT '匿名现场顾客评价凭证',
    ADD UNIQUE KEY uk_order_ticket(ticket_id),
    ADD UNIQUE KEY uk_order_review_token(review_token);
ALTER TABLE t_mbr_consumption MODIFY member_id BIGINT NULL COMMENT '匿名现场消费可空';
ALTER TABLE t_br_barber_review MODIFY member_id BIGINT NULL COMMENT '匿名现场评价可空';
UPDATE t_ap_appointment a JOIN t_apt_payment_order p ON p.appointment_id=a.id AND p.deleted=0
SET a.status=1, a.version=a.version+1
WHERE a.deleted=0 AND a.status=0 AND p.status=2;
