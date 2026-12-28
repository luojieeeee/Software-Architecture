package com.jianai.appointment.infrastructure.messaging;

import com.jianai.appointment.domain.AppointmentCancelledEvent;
import com.jianai.appointment.domain.AppointmentCreatedEvent;
import com.jianai.appointment.domain.AppointmentEventPublisher;
import com.jianai.common.mq.MessagePublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 预约领域事件的发布器（C3 异步场景）—— 领域端口
 * {@link AppointmentEventPublisher} 的**本地消息表**适配实现。
 *
 * <p><b>命名约定：</b>实现类以技术前缀开头（Rabbit*），
 * 一眼能看出是基础设施适配器；接口是领域概念，无前缀。
 *
 * <p><b>发布机制（ADR-005 完全体）：</b>本类不再直接调 RabbitTemplate，
 * 而是把事件写入本地消息表 {@code t_mq_message}（与业务数据**同事务**），
 * 由 {@code MessageRelayJob}（J3，每 5s）扫描补投。这样即使事务提交后
 * 进程崩溃或 RabbitMQ 短暂不可用，事件也不会丢失——Relay 会补偿投递。
 *
 * <p><b>与旧方案（事务提交后直接发 MQ）的区别：</b>旧方案存在
 * 「事务已提交、消息未发出」的崩溃窗口，对「到店签到驱动入队」
 * 这类影响业务状态的事件不可接受，故升级为本地消息表。
 */
@Slf4j
@Component
public class RabbitAppointmentEventPublisher implements AppointmentEventPublisher {

    private final MessagePublisher messagePublisher;

    public RabbitAppointmentEventPublisher(MessagePublisher messagePublisher) {
        this.messagePublisher = messagePublisher;
    }

    /** 发布「预约已创建」事件（bizKey 保证同单号只入队一次） */
    public void publishCreated(AppointmentCreatedEvent event) {
        messagePublisher.save(
                RabbitTopology.RK_APPOINTMENT_CREATED + ":" + event.appointmentNo(),
                RabbitTopology.RK_APPOINTMENT_CREATED,
                event.appointmentNo());
    }

    /** 发布「预约已取消」事件 */
    public void publishCancelled(AppointmentCancelledEvent event) {
        messagePublisher.save(
                RabbitTopology.RK_APPOINTMENT_CANCELLED + ":" + event.appointmentNo(),
                RabbitTopology.RK_APPOINTMENT_CANCELLED,
                event.appointmentNo());
    }
}
