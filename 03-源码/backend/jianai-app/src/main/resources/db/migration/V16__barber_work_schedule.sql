CREATE TABLE t_br_schedule (
    barber_id BIGINT NOT NULL COMMENT '技师 ID',
    biz_date DATE NOT NULL COMMENT '班次开始所在营业日',
    start_time TIME NULL COMMENT '开始时间；休息时为空',
    end_time TIME NULL COMMENT '结束时间；早于开始表示跨午夜；休息时为空',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (barber_id, biz_date),
    CONSTRAINT fk_br_schedule_barber FOREIGN KEY (barber_id) REFERENCES t_br_barber (id),
    CONSTRAINT chk_br_schedule_time CHECK (
        (start_time IS NULL AND end_time IS NULL)
        OR (start_time IS NOT NULL AND end_time IS NOT NULL
            AND start_time >= '00:00:00' AND start_time < '24:00:00'
            AND end_time >= '00:00:00' AND end_time < '24:00:00'
            AND start_time <> end_time)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '技师每日排班覆盖';
