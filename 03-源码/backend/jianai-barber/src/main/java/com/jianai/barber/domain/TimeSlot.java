package com.jianai.barber.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 可约时段（值对象）。
 *
 * <p><b>值对象而非实体：</b>时段没有身份标识，两个起止相同的时段完全等价，
 * 可以互相替换。因此用 record 实现，天然不可变。
 *
 * <p>时段为左闭右开区间 {@code [start, end)}，避免相邻时段在边界上
 * 被误判为重叠（14:00-15:00 与 15:00-16:00 不重叠）。
 *
 * <p><b>跨午夜时段：</b>当 {@code end} 早于 {@code start} 时（如 23:00-00:00），
 * 该时段跨越零点，实际含义为 {@code [start, 24:00) ∪ [00:00, end)}。
 * 门店「10:00-02:00」这类跨午夜营业切分出的尾部时段即属此列，
 * 因此 {@link #contains}/{@link #overlaps}/{@link #minutes} 均按环形一日处理。
 *
 * @param start 开始时刻（含）
 * @param end   结束时刻（不含）
 */
public record TimeSlot(LocalTime start, LocalTime end) {

    /** 一日的分钟数，跨午夜折算用 */
    private static final int MINUTES_PER_DAY = 24 * 60;

    /**
     * 时段长度（分钟）。
     *
     * <p>跨午夜时段按次日结束计算：{@code 23:00-00:00} 为 60 分钟。
     * 起止相同时按满一日（1440 分钟）计。
     */
    public int minutes() {
        int raw = minuteOfDay(end) - minuteOfDay(start);
        return raw > 0 ? raw : raw + MINUTES_PER_DAY;
    }

    /**
     * 是否包含指定时刻（含起点、不含终点）。
     *
     * <p>跨午夜时段把零点前后两段并起来看：{@code 23:00-00:00} 包含 23:30。
     */
    public boolean contains(LocalTime time) {
        if (time == null) {
            return false;
        }
        int t = minuteOfDay(time);
        int s = minuteOfDay(start);
        int e = minuteOfDay(end);
        // 同日时段：[start, end)；跨午夜时段：[start, 24:00) ∪ [00:00, end)
        return s < e ? (t >= s && t < e) : (t >= s || t < e);
    }

    /**
     * 判断与另一时段是否重叠（左闭右开，支持跨午夜）。
     *
     * <p>判定规则：任一方起点落在对方区间内即重叠。
     * 相邻时段（14:00-15:00 与 15:00-16:00）起点互不落在对方区间内，故不重叠。
     */
    public boolean overlaps(TimeSlot other) {
        if (other == null) {
            return false;
        }
        return this.contains(other.start()) || other.contains(this.start());
    }

    /** 与指定日期的组合，得到具体的时间点 */
    public LocalDateTime startAt(LocalDate date) {
        return LocalDateTime.of(date, start);
    }

    /**
     * 把一段营业时间按服务时长切分为候选时段。
     *
     * <p><b>切分规则：</b>从 openTime 起，每 {@code serviceMinutes} 一个时段，
     * 最后一个时段必须**完整容纳**服务时长（不足则丢弃），
     * 否则会出现「约了 60 分钟但只剩 30 分钟」的情况。
     *
     * <p><b>跨午夜处理：</b>若 closeTime 早于 openTime（如 10:00 → 02:00），
     * 视为次日凌晨结束。实现上先把结束时刻折算到「次日同一坐标系」
     * （分钟数 +1440）再匀速切分，最后把超过 24:00 的部分对 24 小时取模转回
     * {@link LocalTime}。
     *
     * <p><b>为什么用分钟数而不是 LocalTime 加减：</b>
     * {@code LocalTime.plusMinutes} 会跨天回绕——{@code 23:00.plusMinutes(60)}
     * 得到 {@code 00:00}，它并不晚于 23:59，于是「是否还有剩余时间」的判断失效，
     * 循环会绕一整圈后无限进行下去。改用整数分钟偏移后，
     * 游标单调递增且有明确上界，循环必然终止。
     *
     * @param openTime       开门时间
     * @param closeTime      关门时间
     * @param serviceMinutes 服务时长（分钟）
     * @return 候选时段列表，按开始时间升序
     */
    public static List<TimeSlot> split(LocalTime openTime, LocalTime closeTime, int serviceMinutes) {
        if (openTime == null || closeTime == null || serviceMinutes <= 0) {
            return List.of();
        }
        int openMinute = minuteOfDay(openTime);
        int closeMinute = minuteOfDay(closeTime);
        boolean overnight = closeMinute < openMinute;
        if (!overnight && openMinute >= closeMinute) {
            // open == close：无法推断营业时长（可能是 24 小时营业，也可能是歇业），
            // 保守返回空，由调用方显式配置
            return List.of();
        }
        // 跨午夜时把结束时刻折算到次日坐标系，游标自此单调递增
        int endMinute = overnight ? closeMinute + MINUTES_PER_DAY : closeMinute;

        List<TimeSlot> slots = new ArrayList<>();
        for (int start = openMinute; start + serviceMinutes <= endMinute; start += serviceMinutes) {
            slots.add(new TimeSlot(atMinuteOfDay(start), atMinuteOfDay(start + serviceMinutes)));
        }
        return slots;
    }

    /** 与指定日期的组合，得到结束时间点（跨午夜预约落到次日） */
    public LocalDateTime endAt(LocalDate date) {
        LocalDateTime startAt = LocalDateTime.of(date, start);
        LocalDateTime endAt = LocalDateTime.of(date, end);
        return endAt.isBefore(startAt) ? endAt.plusDays(1) : endAt;
    }

    // ==================== 私有 ====================

    private static int minuteOfDay(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    /** 把可能超过 24:00 的分钟数对一日取模，转回当日内时刻 */
    private static LocalTime atMinuteOfDay(int minute) {
        return LocalTime.of((minute / 60) % 24, minute % 60);
    }
}
