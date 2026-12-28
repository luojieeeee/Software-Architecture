-- ==========================================================
-- 剪爱（Jian.Ai）· V8 本地消息表（ADR-005 可靠投递的数据底座）
--
-- 解决的问题：业务事务提交成功、但 MQ 发送失败（进程崩溃 / RabbitMQ
-- 短暂不可用）时，事件丢失 → 顾客已签到却永远拿不到排队号。
--
-- 机制：领域事件与业务数据在**同一事务**内写入本表（status=PENDING），
-- MessageRelayJob 每 5s 扫描未投递记录补投 MQ（J3），成功后置 SENT。
-- 重复投递由消费端幂等兜底（排队模块按 appointment_no 唯一索引去重）。
--
-- 状态机：PENDING → SENT / FAILED（重试 5 次仍失败转 FAILED 人工处理）
-- ==========================================================

CREATE TABLE IF NOT EXISTS t_mq_message (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    biz_key      VARCHAR(64)  NOT NULL COMMENT '业务唯一键（投递幂等依据），如 queue.checkin:AP2026...',
    exchange     VARCHAR(64)  NOT NULL COMMENT '目标交换机（jianai.topic）',
    routing_key  VARCHAR(64)  NOT NULL COMMENT '路由键（appointment.created 等）',
    payload      TEXT         NOT NULL COMMENT '消息体 JSON',
    status       VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待投递 / SENT 已投递 / FAILED 重试耗尽',
    retry_count  INT          NOT NULL DEFAULT 0 COMMENT '已重试次数（≥5 转 FAILED）',
    next_retry_at DATETIME    NULL COMMENT '下次可投递时间（退避窗口；NULL 表示立即）',
    error_msg    VARCHAR(512) NULL COMMENT '最后一次失败原因',
    created_at   DATETIME     NULL,
    updated_at   DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_biz_key (biz_key),
    KEY idx_status_next (status, next_retry_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '本地消息表（ADR-005）';
