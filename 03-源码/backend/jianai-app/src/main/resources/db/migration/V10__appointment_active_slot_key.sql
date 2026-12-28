-- ============================================================
-- V10: 修复预约防超卖唯一索引「不区分终态」缺陷
-- ============================================================
-- 背景（端到端回归 verify_e2e.py 发现）：
--   ① findOccupyingByBarberAndDate 只查非终态预约
--      （COMPLETED/CANCELED/NO_SHOW 不占用时段）
--   ② available-slots 依①计算 → 终态预约的时段显示「可约」
--   ③ 但唯一索引 uk_barber_date_slot(barber_id, appointment_date,
--      start_time, deleted) 对**所有状态**生效 → 终态行仍占用唯一键
--   ④ 顾客按②的引导提交 → 落库命中③ → 1001「该时段已被预约」
--
-- 即「接口说可约、数据库说已占」，三道防线中的 DB 兜底比业务规则更严。
-- 历史运行反复在同一批日期首档（10:00）留下终态单后，该缺陷必然触发。
--
-- 修复思路（MySQL 无部分唯一索引，用生成列模拟）：
--   新增生成列 active_slot_key —— 仅「非终态且未软删」的行生成非空键值；
--   终态/软删行键值为 NULL。MySQL 唯一索引不约束 NULL，
--   于是终态预约的时段自动释放，可被重新预约；
--   而任意两条**活跃**预约仍不可能同时段（防超卖语义不变）。
--
-- 为什么不改 V1：V1 已执行（Flyway checksum 校验），迁移只可追加。
--
-- 与原索引的行为差异：
--   原：uk_barber_date_slot(barber_id, appointment_date, start_time, deleted)
--       —— 软删后时段可重约（deleted=1 与 0 键值不同），但终态不可
--   新：uk_active_slot(active_slot_key)
--       —— 软删可重约（列值 NULL），终态（含取消/爽约/完成）也可重约
-- ============================================================

ALTER TABLE t_ap_appointment
    ADD COLUMN active_slot_key VARCHAR(80) GENERATED ALWAYS AS (
        IF(status IN (0, 1, 2) AND deleted = 0,
           CONCAT(barber_id, '|', DATE_FORMAT(appointment_date, '%Y-%m-%d'), '|', start_time),
           NULL)
    ) STORED COMMENT '防超卖唯一键：仅 PENDING/CONFIRMED/IN_SERVICE 非空；终态(3/4/5)/软删为 NULL 以释放时段' AFTER start_time,
    DROP INDEX uk_barber_date_slot,
    ADD UNIQUE KEY uk_active_slot (active_slot_key);
