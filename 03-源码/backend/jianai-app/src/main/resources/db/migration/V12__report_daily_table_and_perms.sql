-- ============================================================
-- 剪爱（Jian.Ai）· V12 经营报表模块（report 域落地）
--
-- 1) 建 t_rpt_daily 日报预计算表（FR-19 营业额 / FR-20 技师业绩 / FR-21 看板）
-- 2) 向 t_sys_role_perm 播种 report:read / report:refresh 权限码
--
-- 设计要点：
--   · barber_id IS NULL 表示「门店汇总行」，非 NULL 表示「技师明细行」，
--     两类行共存于一张表（UNION 查询即可，不必拆两张表）
--   · 【关键陷阱】唯一索引不能直接建在 (store_id, barber_id, biz_date)：
--     MySQL 唯一索引允许多个 NULL，门店汇总行（barber_id 为 NULL）
--     可被重复插入 —— J4 每日重跑会产生多行汇总数据。
--     沿用 V10 的思路改用生成列 row_key（把 NULL 编码为 'S'），
--     让「汇总行」也有非空唯一键，重跑即覆盖（幂等）。
--     这是本项目第二次踩「唯一索引维度与业务键维度不一致」的坑。
--   · 预计算结果允许被 J4 覆盖更新，故保留 version 乐观锁；
--     revenue/avg_price 用 DECIMAL(12,2)，禁止 FLOAT（精度事故）
-- ============================================================

CREATE TABLE IF NOT EXISTS t_rpt_daily (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    store_id      BIGINT        NOT NULL COMMENT '门店 ID',
    barber_id     BIGINT        NULL     COMMENT '技师 ID；NULL = 门店汇总行',
    biz_date      DATE         NOT NULL COMMENT '统计日期',
    revenue       DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '营业额（元，仅计已完成状态）',
    order_count   INT          NOT NULL DEFAULT 0 COMMENT '订单量（已完成单数）',
    avg_price     DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '客单价（元）= 营业额 / 订单量',
    no_show_count INT          NOT NULL DEFAULT 0 COMMENT '爽约数（NO_SHOW 单数）',
    version       INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本（预计算结果可被覆盖）',
    deleted       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at    DATETIME     NULL,
    updated_at    DATETIME     NULL,
    -- 生成列：把 NULL 技师编码为 S（Store），保证汇总行也有唯一键
    row_key       VARCHAR(64)  AS (CONCAT(store_id, ':', IF(barber_id IS NULL, 'S', barber_id), ':', biz_date)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rpt_row_key (row_key),
    KEY idx_rpt_date (biz_date),
    KEY idx_rpt_store_date (store_id, biz_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '日报预计算（门店汇总 + 技师明细）';

-- ------------------------------------------------------------
-- 权限播种（RBAC 第 ② 层）
--   report:read     ADMIN / MANAGER（看板、报表、排行查询）
--   report:refresh  ADMIN / MANAGER（手工触发 J4 预计算，演示与补数据用）
-- 顾客（CUSTOMER）不授予任何报表权限 —— 经营数据是门店内部数据
-- ------------------------------------------------------------

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'report:read'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'report:read');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'report:refresh'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'report:refresh');
