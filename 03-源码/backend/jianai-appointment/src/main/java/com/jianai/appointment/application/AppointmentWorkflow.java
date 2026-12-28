package com.jianai.appointment.application;

import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentCancelledEvent;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.common.domain.Money;

import java.time.LocalDate;
import java.time.LocalTime;

public final class AppointmentWorkflow {
    private AppointmentWorkflow() {
    }

    public static Appointment create(String number, Long storeId, Long barberId, Long memberId,
                                     Long serviceId, LocalDate date, LocalTime start,
                                     int duration, Money amount) {
        if (storeId == null || barberId == null || memberId == null || serviceId == null
                || date == null || start == null || number == null || number.isBlank() || duration <= 0) {
            throw new IllegalArgumentException("预约单号、关联档案、时间和服务时长必须有效");
        }
        return Appointment.restore(null, number.trim(), storeId, barberId, memberId, serviceId,
                date, start, start.plusMinutes(duration), AppointmentStatus.PENDING,
                amount == null ? Money.zero() : amount, null, 0, null, null);
    }

    public static AppointmentCancelledEvent cancel(Appointment appointment, String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("取消原因不能为空");
        transition(appointment, AppointmentStatus.CANCELED);
        appointment.setCancelReason(reason.trim());
        return AppointmentCancelledEvent.of(appointment, appointment.getCancelReason());
    }

    public static void transition(Appointment appointment, AppointmentStatus target) {
        AppointmentStatus current = appointment.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new IllegalStateException("预约状态不允许迁移：" + current.getLabel() + " → " + target.getLabel()
                    + "（单号 " + appointment.getAppointmentNo() + "）");
        }
        appointment.setStatus(target);
    }
}
