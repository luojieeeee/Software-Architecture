CREATE TABLE t_ops_closure (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    store_id BIGINT NOT NULL,
    barber_id BIGINT NULL,
    starts_at DATETIME NOT NULL,
    ends_at DATETIME NOT NULL,
    reason VARCHAR(160) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    revoked_at DATETIME(6) NULL,
    INDEX ix_closure_scope (store_id, barber_id, starts_at, ends_at),
    CONSTRAINT chk_closure_interval CHECK (ends_at > starts_at)
);

CREATE TABLE t_ops_notice (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    event_key VARCHAR(110) NOT NULL,
    title VARCHAR(80) NOT NULL,
    body VARCHAR(350) NOT NULL,
    target VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at DATETIME(6) NULL,
    UNIQUE KEY uk_notice_event (member_id, event_key),
    INDEX ix_notice_inbox (member_id, read_at, id)
);

CREATE TABLE t_ops_cash_desk (
    store_id BIGINT PRIMARY KEY
);

CREATE TABLE t_ops_tender (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    store_id BIGINT NOT NULL,
    payment_no VARCHAR(32) NOT NULL,
    pay_type TINYINT NOT NULL,
    action_type TINYINT NOT NULL COMMENT '1收款 2退款',
    amount DECIMAL(12,2) NOT NULL,
    handled_by BIGINT NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_tender_action (payment_no, action_type),
    INDEX ix_tender_time (store_id, occurred_at, id)
);

INSERT INTO t_ops_tender(store_id,payment_no,pay_type,action_type,amount,occurred_at)
SELECT a.store_id,p.payment_no,p.pay_type,1,p.amount,p.paid_at
FROM t_apt_payment_order p JOIN t_ap_appointment a ON a.id=p.appointment_id
WHERE p.deleted=0 AND a.deleted=0 AND p.paid_at IS NOT NULL;

INSERT INTO t_ops_tender(store_id,payment_no,pay_type,action_type,amount,occurred_at)
SELECT a.store_id,p.payment_no,p.pay_type,2,p.refund_amount,c.refunded_at
FROM t_apt_payment_order p JOIN t_ap_appointment a ON a.id=p.appointment_id
JOIN t_mbr_consumption c ON c.payment_no COLLATE utf8mb4_unicode_ci=p.payment_no COLLATE utf8mb4_unicode_ci
WHERE p.deleted=0 AND a.deleted=0 AND p.status=4 AND c.refunded_at IS NOT NULL AND p.refund_amount>0;

CREATE TABLE t_ops_shift_close (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    store_id BIGINT NOT NULL,
    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    opening_cash DECIMAL(12,2) NOT NULL,
    counted_cash DECIMAL(12,2) NOT NULL,
    expected_cash DECIMAL(12,2) NOT NULL,
    note VARCHAR(250) NULL,
    closed_by BIGINT NOT NULL,
    UNIQUE KEY uk_shift_end (store_id, ends_at)
);
