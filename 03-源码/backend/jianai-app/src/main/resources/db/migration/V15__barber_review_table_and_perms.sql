-- ==========================================================
-- 剪爱（Jian.Ai）· V15 技师评价（review 域 · FR-06）
--
-- 1) 建 t_br_barber_review 表（服务完成后顾客评价）
-- 2) 向 t_sys_role_perm 播种 review:* 权限码
--
-- 设计要点（与 04-数据架构视图.md §4.2 / 03-逻辑架构视图.md 一致）：
--   * 评价必须基于【已完成】的预约，且评价人须为预约本人（数据级校验）
--   * 同一预约仅允许评价一次（uk_appointment_review 唯一约束兜底）
--   * 评价创建后聚合更新技师综合评分（t_bar_barber.score），FR-06「评价与评分」
--
-- 权限分配：
--   review:create 发表评价 —— CUSTOMER（本人已完成预约）
--   review:read   查看评价 —— ADMIN / MANAGER / CUSTOMER
-- ==========================================================

CREATE TABLE IF NOT EXISTS t_br_barber_review (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    appointment_id BIGINT       NOT NULL COMMENT '关联预约（评价须基于已完成预约）',
    barber_id      BIGINT       NOT NULL COMMENT '被评价技师',
    member_id      BIGINT       NOT NULL COMMENT '评价人（顾客）',
    score          TINYINT      NOT NULL COMMENT '评分 1-5',
    content        VARCHAR(500) NULL     COMMENT '评价内容',
    version        INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted        TINYINT      NOT NULL DEFAULT 0,
    created_at     DATETIME     NULL,
    updated_at     DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_appointment_review (appointment_id),
    KEY idx_barber (barber_id),
    KEY idx_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '技师评价（FR-06）';

-- ---------- 权限播种（幂等：已存在则跳过） ----------

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'review:create'
FROM t_sys_role r
WHERE r.role_code IN ('CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'review:create');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'review:read'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'review:read');
