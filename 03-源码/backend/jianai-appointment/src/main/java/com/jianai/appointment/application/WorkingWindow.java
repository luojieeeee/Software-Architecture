package com.jianai.appointment.application;

import com.jianai.barber.domain.BarberSchedule;
import com.jianai.barber.domain.TimeSlot;
import com.jianai.store.domain.Store;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.stream.Stream;

record WorkingWindow(LocalDateTime start, LocalDateTime end) {
    static WorkingWindow of(LocalDate date, LocalTime start, LocalTime end) {
        return new WorkingWindow(date.atTime(start), new TimeSlot(start, end).endAt(date));
    }

    static Stream<WorkingWindow> forStartDate(LocalDate date, Store store, Map<LocalDate, BarberSchedule> shifts) {
        return Stream.of(date.minusDays(1), date).flatMap(day -> {
            BarberSchedule shift = shifts.get(day);
            if (shift == null) return Stream.of(of(day, store.getOpenTime(), store.getCloseTime()));
            if (shift.startTime() == null) return Stream.empty();
            return Stream.of(of(day, shift.startTime(), shift.endTime()));
        });
    }

    boolean contains(LocalDateTime from, LocalDateTime until) {
        return !from.isBefore(start) && !until.isAfter(end) && from.isBefore(until);
    }

    boolean overlaps(LocalDateTime from, LocalDateTime until) {
        return start.isBefore(until) && from.isBefore(end);
    }

    Stream<LocalDateTime> slotStarts(int serviceMinutes) {
        return Stream.iterate(start, time -> contains(time, time.plusMinutes(serviceMinutes)),
                time -> time.plusMinutes(serviceMinutes));
    }
}
