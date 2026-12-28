package com.jianai.appointment.domain;

import java.time.LocalDateTime;

/**
 * 预约已取消事件。
 *
 * <p>取消后需要：① 释放时段 ② 触发退款（若已支付）③ 通知顾客。
 * ③ 走 MQ；② 在支付域处理，**不在本事件里**（见 §4.6.3）。
 */
public record AppointmentCancelledEvent(
        Long appointmentId,
        String appointmentNo,
        Long memberId,
        String reason,
        LocalDateTime occurredAt) implements DomainEvent {

    public static AppointmentCancelledEvent of(Appointment appointment, String reason) {
        return new AppointmentCancelledEvent(
                appointment.getId(),
                appointment.getAppointmentNo(),
                appointment.getMemberId(),
                reason,
                LocalDateTime.now());
    }
}
