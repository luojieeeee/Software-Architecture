package com.jianai.queue.controller.messaging;

/**
 * 排队模块的 MQ 拓扑常量。
 *
 * <p>注意：{@link #QUEUE_CHECKIN} 的取值必须与预约模块
 * {@code RabbitTopology.QUEUE_QUEUE_CHECKIN} 完全一致 —— 两个模块通过
 * 这条共享的「队列名字符串」耦合，而非通过 Java 类型依赖，从而保持编译期解耦。
 */
public final class QueueTopology {

    private QueueTopology() {
    }

    /** 到店签到事件队列（与 appointment 模块 RabbitTopology.QUEUE_QUEUE_CHECKIN 同名） */
    public static final String QUEUE_CHECKIN = "jianai.queue.queue.checkin";
}
