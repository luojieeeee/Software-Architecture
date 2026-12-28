package com.jianai.appointment.domain;

import java.time.LocalDateTime;

/**
 * 预约已创建事件。
 *
 * <p>触发后由 application 层发送站内信/短信通知（经 RabbitMQ 异步化，ADR-005）。
 * 顾客不应在同步请求里等短信接口返回。
 */
public record AppointmentCreatedEvent(
        Long appointmentId,
        String appointmentNo,
        Long memberId,
        Long storeId,
        Long barberId,
        LocalDateTime serviceStartAt,
        LocalDateTime occurredAt) implements DomainEvent {

    public static AppointmentCreatedEvent of(Appointment appointment) {
        return new AppointmentCreatedEvent(
                appointment.getId(),
                appointment.getAppointmentNo(),
                appointment.getMemberId(),
                appointment.getStoreId(),
                appointment.getBarberId(),
                appointment.getAppointmentDate().atTime(appointment.getStartTime()),
                LocalDateTime.now());
    }
}
