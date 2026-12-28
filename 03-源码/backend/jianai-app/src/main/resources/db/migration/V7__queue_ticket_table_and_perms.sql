-- ==========================================================
-- 剪爱（Jian.Ai）· V7 排队叫号模块
--
-- 1) 建 t_que_ticket 表（FR-16/17/18 的数据底座）
-- 2) 向 t_sys_role_perm 播种 queue:* 权限码
--
-- 权限分配（与 03-逻辑架构视图.md §3.5.2 接口表一致）：
--   queue:checkin  全员（顾客自签 / 店员代散客）
--   queue:read     全员（顾客看进度 / 店员看队列）
--   queue:call     ADMIN / MANAGER / BARBER（叫号）
--   queue:skip     ADMIN / MANAGER / BARBER（跳过）
--
-- 数据级过滤（Service 层）在此之上再限制：
--   店长仅本店、技师仅本人票（见 QueueApplicationService.assertQueueScope）。
-- ==========================================================

CREATE TABLE IF NOT EXISTS t_que_ticket (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    ticket_no     VARCHAR(16)  NOT NULL COMMENT '票号，如 A012',
    store_id      BIGINT       NOT NULL COMMENT '门店（数据级过滤列）',
    barber_id     BIGINT       NOT NULL COMMENT '技师',
    member_id     BIGINT       NULL     COMMENT '会员；散客为 NULL',
    appointment_no VARCHAR(24) NULL     COMMENT '关联预约单号；异步入队幂等去重（散客 NULL）',
    seq_no        INT          NOT NULL COMMENT '队列内序号（同 store+barber+日 内递增）',
    status        TINYINT      NOT NULL COMMENT '1 等待中 / 2 叫号中 / 3 服务中 / 4 已完成 / 5 已跳过',
    skip_count    TINYINT      NOT NULL DEFAULT 0 COMMENT '跳过次数（≥2 自动标记爽约）',
    checkin_at    DATETIME     NOT NULL COMMENT '签到时间',
    version       INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted       TINYINT      NOT NULL DEFAULT 0,
    created_at    DATETIME     NULL,
    updated_at    DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_store_barber_seq (store_id, barber_id, seq_no),
    UNIQUE KEY uk_appointment_no (appointment_no),
    KEY idx_store_status (store_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '排队号';

-- ---------- 权限播种（幂等：已存在则跳过） ----------

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'queue:checkin'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'BARBER', 'CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'queue:checkin');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'queue:read'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'BARBER', 'CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'queue:read');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'queue:call'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'BARBER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'queue:call');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'queue:skip'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'BARBER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'queue:skip');
