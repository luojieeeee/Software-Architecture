package com.jianai.appointment.application;

import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.barber.domain.BarberSchedule;
import com.jianai.barber.domain.BarberScheduleRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.store.domain.Store;
import com.jianai.store.domain.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BarberScheduleApplicationService {
    private final BarberRepository barberRepository;
    private final BarberScheduleRepository scheduleRepository;
    private final StoreRepository storeRepository;
    private final AppointmentRepository appointmentRepository;
    private final SlotAvailabilityService availability;

    @Transactional(readOnly = true)
    public Schedule get(Long barberId, LocalDate date) {
        Barber barber = barberRepository.findById(barberId)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        assertScope(barber);
        BarberSchedule shift = availability.schedules(barberId, date, date).get(date);
        Store store = loadStore(barber);
        if (shift == null) return new Schedule(Mode.STORE_HOURS, store.getOpenTime(), store.getCloseTime());
        if (shift.startTime() == null) return new Schedule(Mode.DAY_OFF, null, null);
        return new Schedule(Mode.CUSTOM, shift.startTime(), shift.endTime());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Schedule replace(Long barberId, LocalDate date, Schedule request) {
        Barber barber = barberRepository.findByIdForUpdate(barberId)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        assertScope(barber);
        Store store = loadStore(barber);
        Map<LocalDate, BarberSchedule> shifts = availability.schedules(barberId, date.minusDays(1), date.plusDays(1));
        Mode mode = request.mode();
        if (mode == null) throw new BizException(ErrorCode.BAD_REQUEST, "请选择排班方式");
        if (mode == Mode.STORE_HOURS) {
            shifts.remove(date);
        } else if (mode == Mode.DAY_OFF) {
            shifts.put(date, new BarberSchedule(barberId, date, null, null));
        } else {
            LocalTime start = request.startTime();
            LocalTime end = request.endTime();
            if (start == null || end == null || start.equals(end)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "请填写不同的排班开始和结束时间");
            }
            WorkingWindow window = WorkingWindow.of(date, start, end);
            if (!WorkingWindow.of(date, store.getOpenTime(), store.getCloseTime()).contains(window.start(), window.end())) {
                throw new BizException(ErrorCode.APPOINTMENT_OUT_OF_BUSINESS_HOURS, "排班须完整落在门店营业时间内");
            }
            shifts.put(date, new BarberSchedule(barberId, date, start, end));
        }

        // 本次调整可能影响本营业日以及次日凌晨开始的预约。
        boolean hasUncoveredBooking = appointmentRepository.findOccupyingInRange(barberId, date, date.plusDays(1))
                .stream()
                .map(booking -> WorkingWindow.of(booking.getAppointmentDate(), booking.getStartTime(), booking.getEndTime()))
                .anyMatch(booking -> WorkingWindow.forStartDate(booking.start().toLocalDate(), store, shifts)
                        .noneMatch(window -> window.contains(booking.start(), booking.end())));
        if (hasUncoveredBooking) {
            throw new BizException(ErrorCode.CONFLICT, "调整后的排班无法覆盖现有预约，请先处理相关预约");
        }
        if (mode == Mode.STORE_HOURS) {
            scheduleRepository.delete(barberId, date);
            return new Schedule(mode, store.getOpenTime(), store.getCloseTime());
        }
        BarberSchedule shift = shifts.get(date);
        scheduleRepository.save(shift);
        return new Schedule(mode, shift.startTime(), shift.endTime());
    }

    private Store loadStore(Barber barber) {
        return storeRepository.findById(barber.getStoreId())
                .orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
    }

    private void assertScope(Barber barber) {
        CurrentUser user = CurrentUserHolder.getOrAnonymous();
        if (user.isAdmin()) return;
        if (!RoleCode.MANAGER.name().equals(user.role())) throw new BizException(ErrorCode.FORBIDDEN);
        if (!barber.getStoreId().equals(user.storeId())) {
            throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        }
    }

    public enum Mode { STORE_HOURS, CUSTOM, DAY_OFF }

    public record Schedule(Mode mode, LocalTime startTime, LocalTime endTime) { }
}
