package com.jianai.common.mq;

import com.jianai.common.infrastructure.persistence.MqMessagePO;
import com.jianai.common.infrastructure.persistence.MqMessageMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 本地消息表 Relay（定时任务 J3，对应 06-运行架构视图.md §6.7）。
 *
 * <p>每 5 秒扫描 {@code t_mq_message} 中待投递（PENDING）的记录，
 * 补投到 RabbitMQ，成功后置 SENT；失败按指数退避重试，
 * 重试 {@value MqMessagePO#MAX_RETRY} 次仍失败转 FAILED（人工处理）。
 *
 * <p><b>重复投递的安全性：</b>Relay 崩溃在「已投递未置 SENT」之间隙时，
 * 下次扫描会重新投递同一条消息——因此**消费端必须幂等**
 * （排队模块按 {@code appointment_no} 唯一索引去重）。
 * 这是最终一致系统的标准取舍：投递端保证「至少一次」，
 * 消费端保证「重复无害」。
 *
 * <p><b>失败隔离：</b>单条消息处理异常不会中断整批，
 * 仅影响该条的重试计时。
 */
@Slf4j
@Component
public class MessageRelayJob {

    /** 单批扫描上限：一次处理过多会长时间占用数据库连接 */
    private static final int BATCH_SIZE = 100;

    private final MqMessageMapper mqMessageMapper;

    private final RabbitTemplate rabbitTemplate;

    public MessageRelayJob(MqMessageMapper mqMessageMapper, RabbitTemplate rabbitTemplate) {
        this.mqMessageMapper = mqMessageMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * 每 5s 执行一次（fixedDelay：上一批结束后再计时，避免堆积）。
     * 间隔可通过 {@code jianai.mq.relay.interval-ms} 配置覆盖（测试可调小）。
     */
    @Scheduled(fixedDelayString = "${jianai.mq.relay.interval-ms:5000}",
            initialDelayString = "${jianai.mq.relay.initial-delay-ms:3000}")
    public void relay() {
        List<MqMessagePO> due = mqMessageMapper.selectDueMessages(LocalDateTime.now(), BATCH_SIZE);
        if (due.isEmpty()) {
            return;
        }
        log.debug("Relay 扫描到待投递消息 {} 条", due.size());
        for (MqMessagePO msg : due) {
            try {
                rabbitTemplate.convertAndSend(msg.getExchange(), msg.getRoutingKey(), msg.getPayload());
                mqMessageMapper.markSent(msg.getId());
                log.info("Relay 投递成功 bizKey={} rk={}", msg.getBizKey(), msg.getRoutingKey());
            } catch (Exception e) {
                handleFailure(msg, e);
            }
        }
    }

    /** 失败处理：指数退避（1s/2s/4s/8s/16s），达到上限转 FAILED */
    private void handleFailure(MqMessagePO msg, Exception e) {
        int nextRetry = msg.getRetryCount() + 1;
        long backoffSeconds = 1L << Math.min(nextRetry - 1, 5); // 1,2,4,8,16,32s 封顶
        LocalDateTime nextRetryAt = LocalDateTime.now().plusSeconds(backoffSeconds);
        mqMessageMapper.markRetry(msg.getId(), nextRetryAt,
                abbreviate(e.getMessage()), MqMessagePO.MAX_RETRY);
        if (nextRetry >= MqMessagePO.MAX_RETRY) {
            log.error("Relay 投递连续失败 {} 次，转 FAILED 待人工处理 bizKey={}",
                    nextRetry, msg.getBizKey());
        } else {
            log.warn("Relay 投递失败，{}s 后第 {} 次重试 bizKey={} err={}",
                    backoffSeconds, nextRetry, msg.getBizKey(), e.getMessage());
        }
    }

    private String abbreviate(String msg) {
        if (msg == null) {
            return null;
        }
        return msg.length() > 500 ? msg.substring(0, 500) : msg;
    }
}
