package com.jianai.appointment.domain;

import com.jianai.barber.domain.TimeSlot;

import java.time.LocalDate;
import java.util.List;

/**
 * 某技师某日的可约时段集合（值对象）。
 *
 * <p><b>为什么做成值对象而不是在 Service 里摆弄 List：</b>
 * 「剔除已占用时段」是一条**业务规则**（左闭右开重叠判断），
 * 放在 Service 里会散落在多个用例中。收进值对象后可独立单元测试：
 * 给一组候选时段 + 一组已占时段，断言剩余结果。
 *
 * @param storeId  门店 ID
 * @param barberId 技师 ID
 * @param date     日期
 * @param slots    可约时段，按开始时间升序
 */
public record AvailableSlots(Long storeId, Long barberId, LocalDate date, List<TimeSlot> slots) {

    public AvailableSlots {
        slots = slots == null ? List.of() : List.copyOf(slots);
    }

    /** 空结果（门店停业 / 技师休息 / 营业时间无可切时段时返回） */
    public static AvailableSlots empty(Long storeId, Long barberId, LocalDate date) {
        return new AvailableSlots(storeId, barberId, date, List.of());
    }

    /**
     * 剔除已被占用的时段。
     *
     * <p>只要候选时段与任一已占时段**有任何重叠**就剔除，
     * 不做部分裁剪 —— 因为服务时长是固定的，裁剪后的时段不够做一次服务。
     *
     * @param taken 已被占用的时段列表
     * @return 新的 AvailableSlots（值对象不可变，返回新实例）
     */
    public AvailableSlots excludeTaken(List<TimeSlot> taken) {
        if (taken == null || taken.isEmpty()) {
            return this;
        }
        List<TimeSlot> remaining = this.slots.stream()
                .filter(slot -> taken.stream().noneMatch(slot::overlaps))
                .toList();
        return new AvailableSlots(storeId, barberId, date, remaining);
    }

    /** 是否还有可约时段 */
    public boolean hasAny() {
        return !slots.isEmpty();
    }

    /** 可约时段数量 */
    public int count() {
        return slots.size();
    }
}
