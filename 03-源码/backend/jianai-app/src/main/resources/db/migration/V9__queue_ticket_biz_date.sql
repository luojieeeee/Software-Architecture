-- ==========================================================
-- 剪爱（Jian.Ai）· V9 排队号按日序号（修复两个序号缺陷）
--
-- 缺陷 1（跨日撞号）：原唯一索引 uk_store_barber_seq(store_id, barber_id, seq_no)
--   不含日期，而序号按「当日最大 +1」生成——次日第一张票会重新取 1，必然撞历史行。
-- 缺陷 2（并发抢号）：两个签到事务同时读到同一 maxSeq 会生成相同序号，唯一索引
--   拦截后进 DLQ，顾客已签到却拿不到票。
--
-- 修复：
--   1) 新增 biz_date 列，唯一索引改为 (store_id, barber_id, biz_date, seq_no)
--      ——序号按日递增，与 06-运行架构视图.md §6.6.1 R-4 的设计一致；
--   2) 应用层 maxSeqNo 按 biz_date 取号 + 唯一冲突有限重试（代码侧配合）。
-- ==========================================================

ALTER TABLE t_que_ticket
    ADD COLUMN biz_date DATE NULL COMMENT '排队业务日期：序号按日递增，唯一索引组成部分' AFTER seq_no;

-- 历史数据回填：用创建日期填充（既有数据均为当日产生）
UPDATE t_que_ticket SET biz_date = DATE(COALESCE(created_at, NOW())) WHERE biz_date IS NULL;

ALTER TABLE t_que_ticket MODIFY COLUMN biz_date DATE NOT NULL COMMENT '排队业务日期：序号按日递增，唯一索引组成部分';

ALTER TABLE t_que_ticket
    DROP INDEX uk_store_barber_seq,
    ADD UNIQUE KEY uk_store_barber_date_seq (store_id, barber_id, biz_date, seq_no);
