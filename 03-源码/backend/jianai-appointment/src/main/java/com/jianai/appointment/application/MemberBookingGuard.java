package com.jianai.appointment.application;

import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class MemberBookingGuard {
    private final AppointmentRepository appointments;

    /** 调用方先持有技师锁，再锁会员档案，跨技师创建也串行检查。 */
    public void verify(Long memberId, LocalDateTime start, LocalDateTime end) {
        verify(memberId, start, end, null);
    }

    void verify(Long memberId, LocalDateTime start, LocalDateTime end, Long excludedOrder) {
        if (memberId == null) return;
        if (start == null || end == null || !start.isBefore(end)) throw new BizException(ErrorCode.BAD_REQUEST, "服务时段无效");
        appointments.lockMember(memberId);
        boolean overlaps = appointments.findOccupyingByMember(memberId).stream()
                .filter(order -> excludedOrder == null || !excludedOrder.equals(order.getId()))
                .map(order -> WorkingWindow.of(order.getAppointmentDate(), order.getStartTime(), order.getEndTime()))
                .anyMatch(window -> window.overlaps(start, end));
        if (overlaps) throw new BizException(ErrorCode.CONFLICT, "您在该时段已有预约或正在接受服务，请选择其他时间");
    }
}
