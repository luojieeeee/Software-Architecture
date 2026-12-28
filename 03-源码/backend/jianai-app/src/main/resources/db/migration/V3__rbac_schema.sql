-- ==========================================================
-- 剪爱（Jian.Ai）· V3 RBAC 认证鉴权表结构（ADR-006）
--
-- 对应 04-数据架构视图.md §4.2「系统表（RBAC）」：
--   t_sys_user       用户（store_id 为空表示全域 admin）
--   t_sys_role       角色（data_scope: ALL / STORE / SELF）
--   t_sys_user_role  用户-角色（多对一，MVP 按单角色设计但保留多角色结构）
--   t_sys_role_perm  角色-权限码（如 appointment:confirm）
--
-- 种子数据中的密码哈希由 BCrypt(强度 10) 生成，明文仅在
-- 04-演示/ 的演示说明中出现，数据库绝不存明文。
-- ==========================================================

-- ----------------------------------------------------------
-- 用户表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(32)  NOT NULL COMMENT '登录名，全局唯一',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希（强度 10，含盐）',
    nickname      VARCHAR(32)  NULL COMMENT '显示昵称',
    store_id      BIGINT       NULL COMMENT '所属门店 ID；NULL 表示全域（admin）',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 正常',
    version       INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username, deleted),
    KEY idx_sys_user_store (store_id),
    CONSTRAINT fk_sys_user_store FOREIGN KEY (store_id) REFERENCES t_st_store (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '系统用户表';

-- ----------------------------------------------------------
-- 角色表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_sys_role (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(32) NOT NULL COMMENT '角色编码，全局唯一（与 JWT 中的 role 一致）',
    role_name   VARCHAR(32) NOT NULL COMMENT '角色名称',
    data_scope  VARCHAR(16) NOT NULL DEFAULT 'SELF' COMMENT '数据范围：ALL 全域 / STORE 本店 / SELF 本人',
    deleted     TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (role_code, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '系统角色表';

-- ----------------------------------------------------------
-- 用户-角色关联表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_sys_user_role (
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT   NOT NULL COMMENT '用户 ID',
    role_id    BIGINT   NOT NULL COMMENT '角色 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_role (user_id, role_id),
    KEY idx_sys_user_role_role (role_id),
    CONSTRAINT fk_sur_user FOREIGN KEY (user_id) REFERENCES t_sys_user (id),
    CONSTRAINT fk_sur_role FOREIGN KEY (role_id) REFERENCES t_sys_role (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户-角色关联表';

-- ----------------------------------------------------------
-- 角色-权限码关联表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_sys_role_perm (
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id    BIGINT       NOT NULL COMMENT '角色 ID',
    perm_code  VARCHAR(64)  NOT NULL COMMENT '权限码，形如 appointment:confirm',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_perm (role_id, perm_code),
    CONSTRAINT fk_srp_role FOREIGN KEY (role_id) REFERENCES t_sys_role (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '角色-权限码关联表';

-- ==========================================================
-- 种子数据：4 类角色 + 权限码 + 4 个演示账号
--
-- 角色与 03-逻辑架构视图.md §3.3.4 的 RBAC 三层落地对应：
--   ADMIN    全域可见（data_scope = ALL）
--   MANAGER  仅见本店（data_scope = STORE）—— NFR-07 的核心约束对象
--   BARBER   仅见本人相关（data_scope = SELF）
--   CUSTOMER 仅见本人预约（data_scope = SELF）
-- ==========================================================

-- ---------- 角色 ----------
INSERT INTO t_sys_role (role_code, role_name, data_scope)
VALUES ('ADMIN', '系统管理员', 'ALL');

INSERT INTO t_sys_role (role_code, role_name, data_scope)
VALUES ('MANAGER', '店长', 'STORE');

INSERT INTO t_sys_role (role_code, role_name, data_scope)
VALUES ('BARBER', '技师', 'SELF');

INSERT INTO t_sys_role (role_code, role_name, data_scope)
VALUES ('CUSTOMER', '顾客', 'SELF');

-- ---------- 角色-权限码 ----------
-- ADMIN：全部权限
INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, p.perm_code FROM t_sys_role r
JOIN (
    SELECT 'appointment:create' AS perm_code UNION ALL
    SELECT 'appointment:read' UNION ALL
    SELECT 'appointment:list' UNION ALL
    SELECT 'appointment:confirm' UNION ALL
    SELECT 'appointment:arrive' UNION ALL
    SELECT 'appointment:complete' UNION ALL
    SELECT 'appointment:cancel' UNION ALL
    SELECT 'store:manage' UNION ALL
    SELECT 'service:manage' UNION ALL
    SELECT 'barber:manage' UNION ALL
    SELECT 'member:read' UNION ALL
    SELECT 'member:manage' UNION ALL
    SELECT 'queue:manage' UNION ALL
    SELECT 'report:read'
) p ON r.role_code = 'ADMIN';

-- MANAGER：门店经营权（不含全域用户管理）
INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, p.perm_code FROM t_sys_role r
JOIN (
    SELECT 'appointment:read' AS perm_code UNION ALL
    SELECT 'appointment:list' UNION ALL
    SELECT 'appointment:confirm' UNION ALL
    SELECT 'appointment:arrive' UNION ALL
    SELECT 'appointment:complete' UNION ALL
    SELECT 'appointment:cancel' UNION ALL
    SELECT 'store:manage' UNION ALL
    SELECT 'service:manage' UNION ALL
    SELECT 'barber:manage' UNION ALL
    SELECT 'member:read' UNION ALL
    SELECT 'queue:manage' UNION ALL
    SELECT 'report:read'
) p ON r.role_code = 'MANAGER';

-- BARBER：服务执行相关
INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, p.perm_code FROM t_sys_role r
JOIN (
    SELECT 'appointment:read' AS perm_code UNION ALL
    SELECT 'appointment:list' UNION ALL
    SELECT 'appointment:arrive' UNION ALL
    SELECT 'appointment:complete'
) p ON r.role_code = 'BARBER';

-- CUSTOMER：预约下单与查看/取消自己的预约
INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, p.perm_code FROM t_sys_role r
JOIN (
    SELECT 'appointment:create' AS perm_code UNION ALL
    SELECT 'appointment:read' UNION ALL
    SELECT 'appointment:list' UNION ALL
    SELECT 'appointment:cancel'
) p ON r.role_code = 'CUSTOMER';

-- ---------- 演示账号 ----------
-- 密码均为 <账号名规则>123，BCrypt 强度 10，已用 matches() 自校验
INSERT INTO t_sys_user (username, password_hash, nickname, store_id, status)
VALUES ('admin', '$2a$10$ZgLT0oAMlyS7v/7jHaYV4.jcyWGVfDwMj.MdSbsywICSAuPbUTxN.', '超级管理员', NULL, 1);

-- 店长归属国贸店（store_id = 1）
INSERT INTO t_sys_user (username, password_hash, nickname, store_id, status)
VALUES ('manager01', '$2a$10$IunCM.EL5m3SmBAH43upI.nqRmhLaaH8//32rQ/4Do0c8XgKC/bM.', '国贸店长', 1, 1);

-- 技师归属望京店（store_id = 2，跨午夜营业门店）
INSERT INTO t_sys_user (username, password_hash, nickname, store_id, status)
VALUES ('barber01', '$2a$10$PH4PXKK21gPTd3nyiZpmjeh0u6p8N5hx6JAldWbyfhv9ie9VEbA.u.', '望京技师', 2, 1);

INSERT INTO t_sys_user (username, password_hash, nickname, store_id, status)
VALUES ('customer01', '$2a$10$7lVWp9gaWLtAjB/I.BXofe4n6fc/QZrdwwz8pyUt9dFPlktQ/YLdK.', '体验顾客', NULL, 1);

-- ---------- 用户-角色 ----------
INSERT INTO t_sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM t_sys_user u JOIN t_sys_role r ON r.role_code = 'ADMIN'
WHERE u.username = 'admin';

INSERT INTO t_sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM t_sys_user u JOIN t_sys_role r ON r.role_code = 'MANAGER'
WHERE u.username = 'manager01';

INSERT INTO t_sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM t_sys_user u JOIN t_sys_role r ON r.role_code = 'BARBER'
WHERE u.username = 'barber01';

INSERT INTO t_sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM t_sys_user u JOIN t_sys_role r ON r.role_code = 'CUSTOMER'
WHERE u.username = 'customer01';
