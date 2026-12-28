ALTER TABLE t_sys_user ADD COLUMN phone_verified_at DATETIME(6) NULL;

CREATE TABLE t_ops_phone_code (
    id CHAR(36) PRIMARY KEY,
    phone_hash CHAR(64) NOT NULL,
    phone_masked VARCHAR(16) NOT NULL,
    purpose VARCHAR(12) NOT NULL,
    code_hash VARCHAR(72) NOT NULL,
    demo_code CHAR(6) NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    failed_attempts TINYINT NOT NULL DEFAULT 0,
    consumed_at DATETIME(6) NULL,
    UNIQUE KEY uk_phone_code_scope (phone_hash,purpose),
    INDEX ix_phone_code_expiry (expires_at)
);
