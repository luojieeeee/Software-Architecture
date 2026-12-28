-- ==========================================================
-- 剪爱（Jian.Ai）· V1 初始化表结构
--
-- 覆盖 MVP 纵切链路：store → service → barber → appointment
-- 其余模块（member / queue / report）的表结构在后续版本追加。
--
-- 命名规范（05-开发架构视图.md §5.7）：
--   表名   t_<模块缩写>_<业务名>，snake_case
--   字段   snake_case，必有 id / version / deleted / created_at / updated_at
--   金额   DECIMAL(12,2)，禁用 FLOAT/DOUBLE（R6）
--   时间   DATETIME（时刻）/ TIME（时刻）/ DATE（日期）
--
-- 字符集 utf8mb4（支持 emoji，如会员昵称带表情）
-- ==========================================================

-- ----------------------------------------------------------
-- 门店表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_st_store (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    code        VARCHAR(32)  NOT NULL COMMENT '门店编码，全局唯一',
    name        VARCHAR(64)  NOT NULL COMMENT '门店名称',
    address     VARCHAR(255) NOT NULL COMMENT '门店地址',
    phone       VARCHAR(20)  NOT NULL COMMENT '联系电话',
    open_time   TIME         NOT NULL COMMENT '每日开门时间',
    close_time  TIME         NOT NULL COMMENT '每日关门时间（可小于开门时间，表示跨午夜营业）',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：0 已停业 / 1 营业中',
    version     INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 唯一索引含 deleted：逻辑删除后同编码可重新创建
    UNIQUE KEY uk_store_code (code, deleted),
    KEY idx_store_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '门店表';

-- ----------------------------------------------------------
-- 服务项目表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_sv_service_item (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    code             VARCHAR(32)   NOT NULL COMMENT '服务编码，唯一',
    name             VARCHAR(64)   NOT NULL COMMENT '服务名称',
    category_id      BIGINT        NULL COMMENT '分类 ID（洗护/剪发/染烫/造型）',
    price            DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '标准价格（元）',
    duration_minutes INT           NOT NULL COMMENT '服务时长（分钟），预约时段按此切分',
    status           TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：0 已下架 / 1 上架中',
    description      VARCHAR(500)  NULL COMMENT '服务描述',
    version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted          TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_code (code, deleted),
    KEY idx_service_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '服务项目表';

-- ----------------------------------------------------------
-- 技师表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_br_barber (
    id                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    store_id            BIGINT        NOT NULL COMMENT '所属门店 ID',
    name                VARCHAR(32)   NOT NULL COMMENT '技师姓名',
    phone               VARCHAR(20)   NOT NULL COMMENT '联系电话',
    level               TINYINT       NOT NULL DEFAULT 2 COMMENT '职级：1 学徒 / 2 技师 / 3 资深 / 4 总监',
    status              TINYINT       NOT NULL DEFAULT 0 COMMENT '在岗状态：0 休息 / 1 在岗 / 2 已离职',
    rating              DECIMAL(2,1)  NOT NULL DEFAULT 5.0 COMMENT '综合评分 1.0~5.0',
    total_service_count INT           NOT NULL DEFAULT 0 COMMENT '累计完成服务单数',
    version             INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted             TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_barber_phone (phone, deleted),
    KEY idx_barber_store (store_id),
    KEY idx_barber_store_status (store_id, status),
    CONSTRAINT fk_barber_store FOREIGN KEY (store_id) REFERENCES t_st_store (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '技师表';

-- ----------------------------------------------------------
-- 预约表
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_ap_appointment (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    appointment_no  VARCHAR(32)   NOT NULL COMMENT '预约单号，形如 AP20261024143007',
    store_id        BIGINT        NOT NULL COMMENT '门店 ID',
    barber_id       BIGINT        NOT NULL COMMENT '技师 ID',
    member_id       BIGINT        NOT NULL COMMENT '会员 ID',
    service_id      BIGINT        NOT NULL COMMENT '服务项目 ID',
    appointment_date DATE         NOT NULL COMMENT '预约日期',
    start_time      TIME          NOT NULL COMMENT '开始时刻',
    end_time        TIME          NOT NULL COMMENT '结束时刻（= 开始 + 服务时长）',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态：0 待确认 / 1 已确认 / 2 服务中 / 3 已完成 / 4 已取消 / 5 已爽约',
    pay_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '实付金额（元）',
    cancel_reason   VARCHAR(255)  NULL COMMENT '取消原因',
    version         INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_appointment_no (appointment_no),

    -- ========== 防超卖核心索引 ==========
    -- 三层防护的最后一道，也是唯一在所有情况下都可靠的一道：
    --   ① Redis 时段锁   —— 可能因 Redis 故障/重启失效
    --   ② 内存冲突预检    —— 多实例部署下各自为政
    --   ③ 本唯一索引      —— 数据库层面绝对保证
    -- 含 deleted 列：逻辑删除后相同时段可重新被预约
    UNIQUE KEY uk_barber_date_slot (barber_id, appointment_date, start_time, deleted),

    KEY idx_appt_member_date (member_id, appointment_date),
    KEY idx_appt_store_date_status (store_id, appointment_date, status),
    KEY idx_appt_barber_date (barber_id, appointment_date),
    CONSTRAINT fk_appt_store FOREIGN KEY (store_id) REFERENCES t_st_store (id),
    CONSTRAINT fk_appt_barber FOREIGN KEY (barber_id) REFERENCES t_br_barber (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '预约表';
