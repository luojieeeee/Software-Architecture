package com.jianai.appointment.application;

import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.appointment.domain.AvailableSlots;
import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.barber.domain.BarberSchedule;
import com.jianai.barber.domain.BarberScheduleRepository;
import com.jianai.barber.domain.BarberStatus;
import com.jianai.barber.domain.TimeSlot;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.queue.domain.QueueTicketRepository;
import com.jianai.service.domain.ServiceItem;
import com.jianai.service.domain.ServiceItemRepository;
import com.jianai.service.domain.ServiceStatus;
import com.jianai.store.domain.Store;
import com.jianai.store.domain.StoreRepository;
import com.jianai.store.domain.StoreStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SlotAvailabilityService {
    private final StoreRepository storeRepository;
    private final BarberRepository barberRepository;
    private final ServiceItemRepository serviceItemRepository;
    private final AppointmentRepository appointmentRepository;
    private final BarberScheduleRepository scheduleRepository;
    private final QueueTicketRepository queueTickets;

    @Transactional(readOnly = true)
    public AvailableSlots getAvailableSlots(Long storeId, Long barberId, Long serviceId, LocalDate date) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
        Barber barber = barberRepository.findById(barberId)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        ServiceItem service = serviceItemRepository.findById(serviceId)
                .orElseThrow(() -> new BizException(ErrorCode.SERVICE_NOT_FOUND));
        return available(store, barber, date, service.getDurationMinutes(), null, service.getStatus() == ServiceStatus.ON_SALE);
    }

    AvailableSlots available(Store store, Barber barber, LocalDate date, int duration, Long excludedOrder, boolean onSale) {
        Long storeId = store.getId();
        Long barberId = barber.getId();
        if (store.getStatus() != StoreStatus.OPEN || barber.getStatus() != BarberStatus.ON_DUTY
                || !storeId.equals(barber.getStoreId()) || !onSale) {
            return AvailableSlots.empty(storeId, barberId, date);
        }

        LocalDateTime now = LocalDateTime.now();
        List<WorkingWindow> occupied = occupiedWindows(barberId, date, excludedOrder);
        List<TimeSlot> slots = WorkingWindow.forStartDate(date, store, schedules(barberId, date.minusDays(1), date))
                .flatMap(window -> window.slotStarts(duration))
                .filter(start -> start.toLocalDate().equals(date) && !start.isBefore(now))
                .filter(start -> occupied.stream().noneMatch(window -> window.overlaps(start, start.plusMinutes(duration))))
                .filter(start -> !appointmentRepository.hasClosure(storeId, barberId, start, start.plusMinutes(duration)))
                .distinct()
                .sorted()
                .map(start -> new TimeSlot(start.toLocalTime(), start.plusMinutes(duration).toLocalTime()))
                .toList();
        return new AvailableSlots(storeId, barberId, date, slots);
    }

    /** 调用方须在同一事务内持有技师行锁。 */
    void verifyBookable(Store store, Barber barber, ServiceItem service, LocalDateTime start) {
        if (service.getStatus() != ServiceStatus.ON_SALE) {
            throw new BizException(ErrorCode.SERVICE_NOT_FOUND, "服务项目已下架");
        }
        verifyBookable(store, barber, service.getDurationMinutes(), start, null);
    }

    void verifyBookable(Store store, Barber barber, int duration, LocalDateTime start, Long excludedOrder) {
        if (store.getStatus() != StoreStatus.OPEN) throw new BizException(ErrorCode.STORE_NOT_FOUND, "门店已停业");
        if (barber.getStatus() != BarberStatus.ON_DUTY || !barber.getStoreId().equals(store.getId())) {
            throw new BizException(ErrorCode.BARBER_NOT_FOUND, "技师未在该门店提供预约服务");
        }
        if (start.isBefore(LocalDateTime.now())) throw new BizException(ErrorCode.APPOINTMENT_TIME_PASSED);
        LocalDate date = start.toLocalDate();
        LocalDateTime end = start.plusMinutes(duration);
        if (WorkingWindow.forStartDate(date, store, schedules(barber.getId(), date.minusDays(1), date))
                .noneMatch(window -> window.contains(start, end))) {
            throw new BizException(ErrorCode.APPOINTMENT_OUT_OF_BUSINESS_HOURS, "服务须完整落在技师排班时段内");
        }
        if (appointmentRepository.hasClosure(store.getId(), barber.getId(), start, end)) {
            throw new BizException(ErrorCode.CONFLICT, "所选时段门店停业或技师请假");
        }
        if (occupiedWindows(barber.getId(), date, excludedOrder).stream().anyMatch(window -> window.overlaps(start, end))) {
            throw new BizException(ErrorCode.APPOINTMENT_SLOT_TAKEN);
        }
    }

    Map<LocalDate, BarberSchedule> schedules(Long barberId, LocalDate from, LocalDate through) {
        return scheduleRepository.findInRange(barberId, from, through).stream()
                .collect(Collectors.toMap(BarberSchedule::bizDate, Function.identity()));
    }

    private List<WorkingWindow> occupiedWindows(Long barberId, LocalDate date, Long excludedOrder) {
        var booked = appointmentRepository.findOccupyingInRange(barberId, date.minusDays(1), date.plusDays(1)).stream()
                .filter(order -> excludedOrder == null || !excludedOrder.equals(order.getId()))
                .map(appointment -> WorkingWindow.of(appointment.getAppointmentDate(),
                        appointment.getStartTime(), appointment.getEndTime()));
        var serving = queueTickets.findServingByBarber(barberId).stream()
                .map(ticket -> new WorkingWindow(ticket.getServiceStartedAt(), ticket.getServiceEndsAt()));
        return java.util.stream.Stream.concat(booked, serving).toList();
    }
}
