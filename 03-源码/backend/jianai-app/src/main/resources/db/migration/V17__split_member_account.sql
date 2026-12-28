CREATE TABLE t_mbr_account (
    member_id BIGINT NOT NULL COMMENT '会员档案 ID',
    level TINYINT NOT NULL DEFAULT 0 COMMENT '等级（只升不降）',
    balance DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '储值余额',
    points INT NOT NULL DEFAULT 0 COMMENT '积分',
    total_spend DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '累计消费',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1 正常 / 0 冻结',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (member_id),
    KEY idx_member_account_level_status (level, status),
    CONSTRAINT fk_mbr_account_profile FOREIGN KEY (member_id) REFERENCES t_mbr_member (id),
    CONSTRAINT chk_mbr_account_nonnegative CHECK (balance >= 0 AND points >= 0 AND total_spend >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '会员储值及积分账户';

INSERT INTO t_mbr_account (member_id, level, balance, points, total_spend, status, version, updated_at)
SELECT id, level, balance, points, total_spend, status, version, COALESCE(updated_at, NOW())
FROM t_mbr_member;

ALTER TABLE t_mbr_member DROP INDEX idx_member_level_status,
    DROP COLUMN level, DROP COLUMN balance, DROP COLUMN points, DROP COLUMN total_spend,
    DROP COLUMN status, DROP COLUMN version,
    COMMENT = '会员档案';

CREATE VIEW v_mbr_member_account AS
SELECT m.id, m.member_no, m.phone_masked, m.phone_hash, a.level, a.balance, a.points, a.total_spend,
       a.status, a.version, m.deleted, m.created_at, a.updated_at
FROM t_mbr_member m INNER JOIN t_mbr_account a ON a.member_id = m.id;
