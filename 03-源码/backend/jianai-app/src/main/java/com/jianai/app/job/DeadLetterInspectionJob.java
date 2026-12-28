package com.jianai.app.job;

import com.jianai.appointment.infrastructure.messaging.RabbitTopology;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 死信队列巡检（06-运行架构视图 §6.7 · J6）。
 *
 * <p><b>J6 死信队列巡检告警（每 10 分钟）：</b>遍历全部 DLQ，读取积压消息数
 * （{@code channel.messageCount}），超过阈值即告警。DLQ 积压意味着某些事件
 * 消费持续失败，需人工介入排查，否则会影响预约/通知/退款等异步链路。
 *
 * <p><b>只读操作：</b>仅统计不消费，绝不从 DLQ 取走消息（取走会掩盖问题）。
 *
 * <p><b>异常必须吞掉：</b>MQ 短暂不可用不应让巡检任务拖垮调度线程。
 */
@Slf4j
@Component
public class DeadLetterInspectionJob {

    /** 积压告警阈值（条）。超过即 error 级告警。 */
    private static final int ALERT_THRESHOLD = 100;

    private final RabbitTemplate rabbitTemplate;

    public DeadLetterInspectionJob(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /** 全部死信队列（与 RabbitMqConfig 声明一一对应） */
    private static final List<String> DLQ_QUEUES = List.of(
            RabbitTopology.QUEUE_APPOINTMENT_CREATED_DLQ,
            RabbitTopology.QUEUE_APPOINTMENT_CANCELLED_DLQ,
            RabbitTopology.QUEUE_QUEUE_CALLED_DLQ,
            RabbitTopology.QUEUE_PAYMENT_REFUND_DLQ,
            RabbitTopology.QUEUE_QUEUE_CHECKIN_DLQ);

    /** J6：死信队列巡检 —— 每 10 分钟一次 */
    @Scheduled(fixedDelay = 600_000)
    public void inspect() {
        try {
            for (String dlq : DLQ_QUEUES) {
                Long count = rabbitTemplate.execute(channel -> channel.messageCount(dlq));
                int n = count == null ? 0 : count.intValue();
                if (n > ALERT_THRESHOLD) {
                    log.error("J6 死信队列积压告警 dlq={} count={}（超过阈值 {}）",
                            dlq, n, ALERT_THRESHOLD);
                } else if (n > 0) {
                    log.warn("J6 死信队列存在积压 dlq={} count={}", dlq, n);
                }
            }
        } catch (Exception e) {
            log.error("J6 死信队列巡检失败（已吞掉，不影响其他任务）", e);
        }
    }
}
