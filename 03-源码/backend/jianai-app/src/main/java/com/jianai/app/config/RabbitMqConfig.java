package com.jianai.app.config;

import com.jianai.appointment.infrastructure.messaging.RabbitTopology;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 拓扑声明（与 06-运行架构视图.md §6.5 拓扑图对应）。
 *
 * <p><b>为什么用代码声明而非常规的 RabbitMQ 管理台手工建：</b>
 * <ul>
 *   <li>拓扑即代码，换台机器/重装容器后自动重建，不会漏配</li>
 *   <li>队列参数（DLX、TTL）随代码走版本管理，改动可审查</li>
 *   <li>答辩现场 `docker compose up` 后拓扑就绪，无需人工点击</li>
 * </ul>
 *
 * <p><b>死信队列（DLQ）配置：</b>每个业务队列设置
 * {@code x-dead-letter-exchange}，消息处理失败达到重试上限后
 * 自动转入 DLQ，由人工介入而非无限重试。这是 ADR-005 的
 * 可靠性设计落地。
 */
@Configuration
public class RabbitMqConfig {

    // ==================== 交换机 ====================

    /** 主题交换机：按 routing key 模式订阅，便于扩展 */
    @Bean
    public TopicExchange jianaiExchange() {
        return new TopicExchange(RabbitTopology.EXCHANGE, true, false);
    }

    /** 死信交换机 */
    @Bean
    public TopicExchange jianaiDlxExchange() {
        return new TopicExchange(RabbitTopology.DLX_EXCHANGE, true, false);
    }

    // ==================== 业务队列（带死信路由） ====================

    @Bean
    public Queue appointmentCreatedQueue() {
        return QueueBuilder.durable(RabbitTopology.QUEUE_APPOINTMENT_CREATED)
                .withArgument("x-dead-letter-exchange", RabbitTopology.DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopology.QUEUE_APPOINTMENT_CREATED_DLQ)
                .build();
    }

    @Bean
    public Queue appointmentCancelledQueue() {
        return QueueBuilder.durable(RabbitTopology.QUEUE_APPOINTMENT_CANCELLED)
                .withArgument("x-dead-letter-exchange", RabbitTopology.DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopology.QUEUE_APPOINTMENT_CANCELLED_DLQ)
                .build();
    }

    @Bean
    public Queue queueCalledQueue() {
        return QueueBuilder.durable(RabbitTopology.QUEUE_QUEUE_CALLED)
                .withArgument("x-dead-letter-exchange", RabbitTopology.DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopology.QUEUE_QUEUE_CALLED_DLQ)
                .build();
    }

    @Bean
    public Queue paymentRefundQueue() {
        return QueueBuilder.durable(RabbitTopology.QUEUE_PAYMENT_REFUND)
                .withArgument("x-dead-letter-exchange", RabbitTopology.DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopology.QUEUE_PAYMENT_REFUND_DLQ)
                .build();
    }

    /** 到店签到事件队列（被排队模块消费，自动入队） */
    @Bean
    public Queue queueCheckinQueue() {
        return QueueBuilder.durable(RabbitTopology.QUEUE_QUEUE_CHECKIN)
                .withArgument("x-dead-letter-exchange", RabbitTopology.DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopology.QUEUE_QUEUE_CHECKIN_DLQ)
                .build();
    }

    // ==================== 死信队列 ====================

    @Bean
    public Queue appointmentCreatedDlq() {
        return new Queue(RabbitTopology.QUEUE_APPOINTMENT_CREATED_DLQ, true);
    }

    @Bean
    public Queue appointmentCancelledDlq() {
        return new Queue(RabbitTopology.QUEUE_APPOINTMENT_CANCELLED_DLQ, true);
    }

    @Bean
    public Queue queueCalledDlq() {
        return new Queue(RabbitTopology.QUEUE_QUEUE_CALLED_DLQ, true);
    }

    @Bean
    public Queue paymentRefundDlq() {
        return new Queue(RabbitTopology.QUEUE_PAYMENT_REFUND_DLQ, true);
    }

    @Bean
    public Queue queueCheckinDlq() {
        return new Queue(RabbitTopology.QUEUE_QUEUE_CHECKIN_DLQ, true);
    }

    // ==================== 绑定 ====================

    @Bean
    public Binding bindAppointmentCreated(TopicExchange jianaiExchange,
                                          Queue appointmentCreatedQueue) {
        return BindingBuilder.bind(appointmentCreatedQueue)
                .to(jianaiExchange)
                .with(RabbitTopology.RK_APPOINTMENT_CREATED);
    }

    @Bean
    public Binding bindAppointmentCancelled(TopicExchange jianaiExchange,
                                            Queue appointmentCancelledQueue) {
        return BindingBuilder.bind(appointmentCancelledQueue)
                .to(jianaiExchange)
                .with(RabbitTopology.RK_APPOINTMENT_CANCELLED);
    }

    @Bean
    public Binding bindQueueCalled(TopicExchange jianaiExchange, Queue queueCalledQueue) {
        return BindingBuilder.bind(queueCalledQueue)
                .to(jianaiExchange)
                .with(RabbitTopology.RK_QUEUE_CALLED);
    }

    @Bean
    public Binding bindPaymentRefund(TopicExchange jianaiExchange, Queue paymentRefundQueue) {
        return BindingBuilder.bind(paymentRefundQueue)
                .to(jianaiExchange)
                .with(RabbitTopology.RK_PAYMENT_REFUND);
    }

    @Bean
    public Binding bindQueueCheckin(TopicExchange jianaiExchange, Queue queueCheckinQueue) {
        return BindingBuilder.bind(queueCheckinQueue)
                .to(jianaiExchange)
                .with(RabbitTopology.RK_QUEUE_CHECKIN);
    }

    // 死信绑定：死信交换机用 fanout 语义（此处用 topic + 精确 key）
    @Bean
    public Binding bindAppointmentCreatedDlq(@Qualifier("jianaiDlxExchange") TopicExchange dlx, Queue appointmentCreatedDlq) {
        return BindingBuilder.bind(appointmentCreatedDlq)
                .to(dlx)
                .with(RabbitTopology.QUEUE_APPOINTMENT_CREATED_DLQ);
    }

    @Bean
    public Binding bindAppointmentCancelledDlq(@Qualifier("jianaiDlxExchange") TopicExchange dlx, Queue appointmentCancelledDlq) {
        return BindingBuilder.bind(appointmentCancelledDlq)
                .to(dlx)
                .with(RabbitTopology.QUEUE_APPOINTMENT_CANCELLED_DLQ);
    }

    @Bean
    public Binding bindQueueCalledDlq(@Qualifier("jianaiDlxExchange") TopicExchange dlx, Queue queueCalledDlq) {
        return BindingBuilder.bind(queueCalledDlq)
                .to(dlx)
                .with(RabbitTopology.QUEUE_QUEUE_CALLED_DLQ);
    }

    @Bean
    public Binding bindPaymentRefundDlq(@Qualifier("jianaiDlxExchange") TopicExchange dlx, Queue paymentRefundDlq) {
        return BindingBuilder.bind(paymentRefundDlq)
                .to(dlx)
                .with(RabbitTopology.QUEUE_PAYMENT_REFUND_DLQ);
    }

    @Bean
    public Binding bindQueueCheckinDlq(@Qualifier("jianaiDlxExchange") TopicExchange dlx, Queue queueCheckinDlq) {
        return BindingBuilder.bind(queueCheckinDlq)
                .to(dlx)
                .with(RabbitTopology.QUEUE_QUEUE_CHECKIN_DLQ);
    }
}
