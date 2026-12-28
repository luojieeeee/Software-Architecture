package com.jianai.appointment.domain;

/**
 * 预约领域事件发布端口（领域层定义的抽象）。
 *
 * <p><b>依赖倒置的又一个实例：</b>领域层只声明「事件需要被发布」，
 * 不关心是发往 RabbitMQ、Kafka 还是进程内总线。实现由
 * {@code infrastructure.messaging.RabbitAppointmentEventPublisher} 提供。
 *
 * <p>好处：单元测试可注入一个内存实现，断言「取消预约后
 * 确实产生了取消事件」，完全不需要起 RabbitMQ 容器。
 */
public interface AppointmentEventPublisher {

    /** 发布「预约已创建」事件 */
    void publishCreated(AppointmentCreatedEvent event);

    /** 发布「预约已取消」事件 */
    void publishCancelled(AppointmentCancelledEvent event);
}
