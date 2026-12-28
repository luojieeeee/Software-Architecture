-- 清理旧流程生成的异常票：预约先开始服务才异步入队，已脱离实际叫号顺序。
DELETE q FROM t_que_ticket q
LEFT JOIN t_ap_appointment a ON a.appointment_no = q.appointment_no COLLATE utf8mb4_unicode_ci AND a.deleted = 0
WHERE q.checkin_at > CURRENT_TIMESTAMP + INTERVAL 1 MINUTE
   OR q.queue_at > CURRENT_TIMESTAMP + INTERVAL 1 MINUTE
   OR (q.appointment_no IS NOT NULL AND
       (a.id IS NULL OR q.checkin_at < TIMESTAMP(a.appointment_date, a.start_time) - INTERVAL 15 MINUTE));

UPDATE t_que_ticket SET status = 5 WHERE status IN (1, 2, 3);

ALTER TABLE t_que_ticket
    ADD COLUMN called_at DATETIME(6) NULL COMMENT '最近一次实际叫号时间',
    ADD COLUMN service_started_at DATETIME(6) NULL COMMENT '实际开始服务时间',
    ADD COLUMN service_ends_at DATETIME(6) NULL COMMENT '预计释放技师时间',
    ADD COLUMN active_member_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 AND status IN (1, 2, 3) THEN member_id ELSE NULL END) STORED,
    ADD COLUMN occupied_barber_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 AND status IN (2, 3) THEN barber_id ELSE NULL END) STORED,
    ADD UNIQUE KEY uk_queue_occupied_barber (occupied_barber_id),
    ADD UNIQUE KEY uk_queue_active_member (active_member_id),
    ADD KEY idx_queue_barber_status (barber_id, status, queue_at, id),
    ADD KEY idx_queue_service_end (status, service_ends_at);
