package com.jianai.appointment.dto;

import com.jianai.appointment.domain.AvailableSlots;
import com.jianai.barber.domain.TimeSlot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 可约时段响应 DTO。
 *
 * <p>把领域对象 {@link AvailableSlots} 摊平为前端友好的结构，
 * 不暴露 {@link TimeSlot} record（前端不需要知道左闭右开语义，
 * 只要 start/end 两个字符串）。
 */
public class AvailableSlotsResponse {

    private Long storeId;

    private Long barberId;

    private LocalDate date;

    /** 可约时段列表，按开始时间升序 */
    private List<Slot> slots;

    /** 可约时段数量，前端可据此显示「仅剩 N 个时段」 */
    private int count;

    /** 单个时段 */
    public static class Slot {

        private LocalTime start;

        private LocalTime end;

        public Slot(LocalTime start, LocalTime end) {
            this.start = start;
            this.end = end;
        }

        public LocalTime getStart() {
            return start;
        }

        public LocalTime getEnd() {
            return end;
        }
    }

    public static AvailableSlotsResponse from(AvailableSlots available) {
        AvailableSlotsResponse r = new AvailableSlotsResponse();
        r.storeId = available.storeId();
        r.barberId = available.barberId();
        r.date = available.date();
        r.slots = available.slots().stream()
                .map(s -> new Slot(s.start(), s.end()))
                .toList();
        r.count = r.slots.size();
        return r;
    }

    public Long getStoreId() {
        return storeId;
    }

    public Long getBarberId() {
        return barberId;
    }

    public LocalDate getDate() {
        return date;
    }

    public List<Slot> getSlots() {
        return slots;
    }

    public int getCount() {
        return count;
    }
}
