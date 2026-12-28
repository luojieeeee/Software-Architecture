-- ============================================================
-- 剪爱（Jian.Ai）· V11 会员模块（member 域落地）
--
-- 1) 建 t_mbr_member / t_mbr_balance_log / t_mbr_point_log 三张表
--    （FR-10 会员档案 / FR-11 储值充值 / FR-12 积分与流水）
-- 2) 向 t_sys_role_perm 播种 member:* 权限码
-- 3) 为演示顾客 customer01 补会员档案（id=4，与 t_sys_user.member_id
--    显式映射对齐——V5 时因无会员主表取 user.id 占位，本次补真实档案）
--
-- 设计要点：
--   · 手机号不明文存储：phone_masked（138****8888 展示）+
--     phone_hash（SHA-256 检索/查重），合规约束 §1.5
--   · balance/points/total_spend 的并发正确性不在表结构层，
--     而在应用层原子条件 UPDATE（R-3，见 MemberMapper）——
--     version 列配合 MP 乐观锁兜底字段级更新
--   · 流水表只增不改：无 version / deleted，审计事实不可消失
-- ============================================================

CREATE TABLE IF NOT EXISTS t_mbr_member (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    member_no    VARCHAR(24)   NOT NULL COMMENT '会员编号，形如 M20261024-0007',
    phone_masked VARCHAR(20)   NOT NULL COMMENT '脱敏手机号 138****8888',
    phone_hash   VARCHAR(64)   NOT NULL COMMENT '手机号 SHA-256 十六进制（检索/查重）',
    level        TINYINT       NOT NULL DEFAULT 0 COMMENT '等级：0 普通 / 1 银卡 / 2 金卡 / 3 钻石（只升不降）',
    balance      DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '储值余额（元）',
    points       INT           NOT NULL DEFAULT 0 COMMENT '积分（1 元消费 = 1 分）',
    total_spend  DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '累计消费（元，决定等级；退费回退）',
    status       TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1 正常 / 0 冻结',
    version      INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted      TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at   DATETIME      NULL,
    updated_at   DATETIME      NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_no (member_no),
    UNIQUE KEY uk_phone_hash (phone_hash),
    KEY idx_member_level_status (level, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '会员（档案+储值账户）';

CREATE TABLE IF NOT EXISTS t_mbr_balance_log (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    member_id     BIGINT        NOT NULL COMMENT '会员 ID',
    biz_type      TINYINT       NOT NULL COMMENT '类型：1 充值 / 2 充值赠送 / 3 消费 / 4 退费',
    amount        DECIMAL(12,2) NOT NULL COMMENT '发生金额（元）',
    balance_after DECIMAL(12,2) NOT NULL COMMENT '本笔后余额快照（元）',
    biz_no        VARCHAR(64)   NOT NULL COMMENT '业务单号：充值单号/预约单号/退费单号',
    created_at    DATETIME      NULL,
    PRIMARY KEY (id),
    KEY idx_balance_member_created (member_id, created_at),
    KEY idx_balance_biz_no (biz_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '储值流水（只增不改）';

CREATE TABLE IF NOT EXISTS t_mbr_point_log (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    member_id    BIGINT       NOT NULL COMMENT '会员 ID',
    biz_type     TINYINT      NOT NULL COMMENT '类型：1 消费赠送 / 2 积分扣减',
    points       INT          NOT NULL COMMENT '变动积分数',
    points_after INT          NOT NULL COMMENT '本笔后积分快照',
    biz_no       VARCHAR(64)  NOT NULL COMMENT '业务单号 / 原因',
    created_at   DATETIME     NULL,
    PRIMARY KEY (id),
    KEY idx_point_member_created (member_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '积分流水（只增不改）';

-- ---------- 种子：customer01 的会员档案 ----------
-- customer01（t_sys_user.id = 4）自 V5 起 member_id 取 user.id 占位；
-- 本次补 id=4 的真实会员档案，使 JWT 的 memberId claim 落到真实会员上。
-- phone_hash = SHA-256('13800000004')；phone_masked 由服务端同规则生成。
INSERT INTO t_mbr_member (id, member_no, phone_masked, phone_hash, level, balance, points, total_spend, status, created_at, updated_at)
SELECT 4, 'M20260101-0001', '138****0004', '59daa874ce11eff1abfcdc63e2042f80e8b84e1c713780ec1ee6a5dd52bcf85d',
       0, 1000.00, 0, 0.00, 1, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_mbr_member WHERE id = 4);

-- ---------- 权限播种（幂等：已存在则跳过） ----------
-- 分配矩阵（与 03-逻辑架构视图.md §3.5.3 会员接口表一致）：
--   member:read     ADMIN / MANAGER / CUSTOMER（顾客经数据级过滤仅本人）
--   member:create   ADMIN / MANAGER
--   member:recharge ADMIN / MANAGER / CUSTOMER（顾客给本人充值）
--   member:consume  ADMIN / MANAGER（支付扣减，店员操作）
--   member:refund   ADMIN / MANAGER
--   member:points   ADMIN / MANAGER（积分扣减）
--   member:manage   ADMIN / MANAGER（冻结/解冻）

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:read'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:read');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:create'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:create');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:recharge'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER', 'CUSTOMER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:recharge');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:consume'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:consume');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:refund'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:refund');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:points'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:points');

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'member:manage'
FROM t_sys_role r
WHERE r.role_code IN ('ADMIN', 'MANAGER')
  AND NOT EXISTS (SELECT 1 FROM t_sys_role_perm rp WHERE rp.role_id = r.id AND rp.perm_code = 'member:manage');
