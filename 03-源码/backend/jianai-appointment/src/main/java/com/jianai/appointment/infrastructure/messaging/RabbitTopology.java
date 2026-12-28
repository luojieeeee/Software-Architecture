package com.jianai.appointment.infrastructure.messaging;

/**
 * RabbitMQ 拓扑常量。
 *
 * <p>与 06-运行架构视图.md §6.5 的拓扑图一一对应：
 * <pre>
 *   jianai.topic (Topic Exchange)
 *        ├── appointment.created  → jianai.queue.appointment.created
 *        ├── appointment.cancelled→ jianai.queue.appointment.cancelled
 *        ├── queue.called         → jianai.queue.queue.called
 *        └── payment.refund       → jianai.queue.payment.refund
 *
 *   每个业务队列都绑定一个死信队列 *.dlq（ADR-005）
 * </pre>
 *
 * <p><b>为什么用 Topic 而非 Direct/Fanout：</b>
 * Topic 支持按 routing key 模式订阅（如 {@code appointment.*}），
 * 将来新增 {@code appointment.reminder} 事件时，已订阅
 * {@code appointment.*} 的消费者无需改动即可收到。
 */
public final class RabbitTopology {

    private RabbitTopology() {
    }

    /** 主题交换机 */
    public static final String EXCHANGE = "jianai.topic";

    /** 死信交换机 */
    public static final String DLX_EXCHANGE = "jianai.dlx";

    // ---------- routing key ----------

    /** 预约已创建 */
    public static final String RK_APPOINTMENT_CREATED = "appointment.created";

    /** 预约已取消 */
    public static final String RK_APPOINTMENT_CANCELLED = "appointment.cancelled";

    /** 排队叫号 */
    public static final String RK_QUEUE_CALLED = "queue.called";

    /** 支付退款 */
    public static final String RK_PAYMENT_REFUND = "payment.refund";

    /** 预约已到店签到（驱动排队模块异步入队） */
    public static final String RK_QUEUE_CHECKIN = "queue.checkin";

    // ---------- queue ----------

    public static final String QUEUE_APPOINTMENT_CREATED = "jianai.queue.appointment.created";

    public static final String QUEUE_APPOINTMENT_CANCELLED = "jianai.queue.appointment.cancelled";

    public static final String QUEUE_QUEUE_CALLED = "jianai.queue.queue.called";

    public static final String QUEUE_PAYMENT_REFUND = "jianai.queue.payment.refund";

    /** 排队模块消费的「到店签到」事件队列（与 queue 模块 QueueTopology 同名常量保持一致） */
    public static final String QUEUE_QUEUE_CHECKIN = "jianai.queue.queue.checkin";

    // ---------- 死信队列 ----------

    public static final String QUEUE_APPOINTMENT_CREATED_DLQ = QUEUE_APPOINTMENT_CREATED + ".dlq";

    public static final String QUEUE_APPOINTMENT_CANCELLED_DLQ = QUEUE_APPOINTMENT_CANCELLED + ".dlq";

    public static final String QUEUE_QUEUE_CALLED_DLQ = QUEUE_QUEUE_CALLED + ".dlq";

    public static final String QUEUE_PAYMENT_REFUND_DLQ = QUEUE_PAYMENT_REFUND + ".dlq";

    public static final String QUEUE_QUEUE_CHECKIN_DLQ = QUEUE_QUEUE_CHECKIN + ".dlq";
}
