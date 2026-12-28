-- ============================================================
-- 剪爱（Jian.Ai）· V13 服务分类表补建 + 种子
--
-- 缺陷来源：端到端验证 report 模块时发现 ——
--   t_sv_service_item.category_id 引用了分类，但 V1__init_schema
--   从未创建分类表，导致「品类营收占比」聚合 SQL 直接报
--   Table 'jianai.t_sv_category' doesn't exist（看板接口 500）。
--
-- 这是「文档设计了表、代码引用了表、但迁移漏建」的典型缺口：
-- 编译期与启动期都不会报错，只有真正查到这条 SQL 才暴露。
--
-- 表名前缀说明：service 域实际落地为 t_sv_（V1 建的
-- t_sv_service_item），与 04 数据字典原写的 t_svc_ 不同，
-- 本次以代码为准统一为 t_sv_，并同步修订文档。
-- ============================================================

CREATE TABLE IF NOT EXISTS t_sv_category (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name       VARCHAR(64)  NOT NULL COMMENT '分类名称，如 剪发 / 烫染 / 护理',
    sort_no    INT          NOT NULL DEFAULT 0 COMMENT '排序号（升序）',
    deleted    TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at DATETIME     NULL,
    updated_at DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sv_category_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '服务分类';

-- 种子：与 t_sv_service_item.category_id 的既有取值对齐（1 / 3）
INSERT IGNORE INTO t_sv_category (id, name, sort_no) VALUES
    (1, '剪发', 1),
    (2, '护理', 2),
    (3, '烫染', 3);
