-- ==========================================================
-- 剪爱（Jian.Ai）· V14 支付单（payment 域）
--
-- 1) 建 t_apt_payment_order 表（与预约同事务写入，NFR-09 数据一致性落点）
-- 2) 向 t_sys_role_perm 播种 payment:* 权限码
--
-- 设计要点（与 04-数据架构视图.md §4.6 / ADR-010 一致）：
--   * 支付单与预约同库同事务：预约创建成功 ⇔ 支付单已落库（本地事务保证原子性）
--   * 支付环节本地模拟（MockPaymentGateway），不做真实微信/支付宝
--   * 支付状态机与预约状态机【正交】：t_apt_payment_order.status 独立演进
--     （CREATED/PAID/REFUNDING/REFUNDED/FAILED），退款不污染预约状态
--   * 储值支付(pay_type=1)的余额扣减由 member 域经事件消费（本期退款仅流转支付单状态）
--
-- 权限分配（与 03-逻辑架构视图.md §3.5.2 接口表一致）：
--   payment:pay    顾客本人 / 店员代付 —— CUSTOMER / ADMIN / MANAGER
--   payment:refund 退款（资金操作）    —— ADMIN / MANAGER
--   payment:read   查询支付单          —— CUSTOMER / ADMIN / MANAGER
-- ==========================================================

CREATE TABLE IF NOT EXISTS t_apt_payment_order (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    payment_no     VARCHAR(32)   NOT NULL COMMENT '支付单号 PAY+yyyyMMdd+6位序列',
    appointment_id BIGINT        NOT NULL COMMENT '关联预约（同事务写入）',
    pay_type       TINYINT       NOT NULL DEFAULT 2 COMMENT '1 储值余额 / 2 模拟在线支付',
    amount         DECIMAL(12,2) NOT NULL COMMENT '支付金额（元）',
    status         TINYINT       NOT NULL DEFAULT 1 COMMENT '1 CREATED / 2 PAID / 3 REFUNDING / 4 REFUNDED / 5 FAILED',
    paid_at        DATETIME      NULL     COMMENT '支付成功时间',
    refund_amount  DECIMAL(12,2) NULL     COMMENT '退款金额（元）',
    version        INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted        TINYINT       NOT NULL DEFAULT 0,
    created_at     DATETIME      NULL,
    updated_at     DATETIME      NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_no (payment_no),
    KEY idx_appointment (appointment_id),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '支付单（与预约同事务，本地模拟支付）';

-- ---------- 权限播种（幂等：已存在则跳过） ----------

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'payment:pay'
FROM t_sys_role r
WHERE r.role_code IN ('CUSTOMER', 'ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'payment:pay');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'payment:refund'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'payment:refund');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'payment:read'
FROM t_sys_role r
WHERE r.role_code IN ('CUSTOMER', 'ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'payment:read');
