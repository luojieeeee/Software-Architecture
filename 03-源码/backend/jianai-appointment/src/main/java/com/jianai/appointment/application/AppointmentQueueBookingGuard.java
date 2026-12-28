package com.jianai.appointment.application;

import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.queue.domain.QueueBookingGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class AppointmentQueueBookingGuard implements QueueBookingGuard {
    private final AppointmentRepository appointments;
    private final WalkInOrderService walkIns;

    @Override
    public void walkInStarted(com.jianai.queue.domain.QueueTicket ticket, Long serviceId, String name, java.math.BigDecimal price) {
        walkIns.started(ticket, serviceId, name, price);
    }

    @Override
    public void walkInFinished(com.jianai.queue.domain.QueueTicket ticket) { walkIns.finished(ticket); }

    @Override
    public void verifyOpen(Long storeId, Long barberId, LocalDateTime start, LocalDateTime end) {
        if (appointments.hasClosure(storeId, barberId, start, end)) {
            throw new BizException(ErrorCode.CONFLICT, "门店停业或技师请假期间不可开始服务");
        }
    }

    @Override
    public void verifyServiceWindow(Long barberId, String appointmentNo, LocalDateTime start, LocalDateTime end) {
        boolean overlaps = appointments.findOccupyingInRange(
                        barberId, start.toLocalDate().minusDays(1), end.toLocalDate()).stream()
                .filter(appt -> !appt.getAppointmentNo().equals(appointmentNo))
                .map(appt -> WorkingWindow.of(appt.getAppointmentDate(), appt.getStartTime(), appt.getEndTime()))
                .anyMatch(window -> window.overlaps(start, end));
        if (overlaps) {
            throw new BizException(ErrorCode.APPOINTMENT_SLOT_TAKEN, "服务时段与该技师的另一笔预约冲突");
        }
    }
}
