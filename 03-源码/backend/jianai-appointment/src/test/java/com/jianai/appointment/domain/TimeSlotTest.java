package com.jianai.appointment.domain;

import com.jianai.barber.domain.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 可约时段切分测试（C2 场景的核心算法）。
 *
 * <p>重点覆盖<b>跨午夜营业</b>这一分支 —— 它是最容易出错的地方，
 * 也是普通「start + n 分钟」实现会漏掉的情况。
 */
class TimeSlotTest {

    @Test
    @DisplayName("同日营业：10:00-22:00，服务 60 分钟 → 12 个时段")
    void shouldSplitSameDay() {
        List<TimeSlot> slots = TimeSlot.split(
                LocalTime.of(10, 0), LocalTime.of(22, 0), 60);

        assertEquals(12, slots.size());
        assertEquals(LocalTime.of(10, 0), slots.get(0).start());
        assertEquals(LocalTime.of(11, 0), slots.get(0).end());
        assertEquals(LocalTime.of(21, 0), slots.get(11).start());
        assertEquals(LocalTime.of(22, 0), slots.get(11).end());
    }

    @Test
    @DisplayName("尾段时间不足一个服务时长时应丢弃，不产生半截时段")
    void shouldDropIncompleteTailSlot() {
        // 10:00-11:30，服务 60 分钟：10:00-11:00 可约，剩 30 分钟不足以做完整服务
        List<TimeSlot> slots = TimeSlot.split(
                LocalTime.of(10, 0), LocalTime.of(11, 30), 60);

        assertEquals(1, slots.size());
        assertEquals(LocalTime.of(11, 0), slots.get(0).end());
    }

    @Test
    @DisplayName("跨午夜营业：10:00-02:00，服务 60 分钟")
    void shouldSplitOvernight() {
        List<TimeSlot> slots = TimeSlot.split(
                LocalTime.of(10, 0), LocalTime.of(2, 0), 60);

        // 同日部分 10:00-24:00 = 14 个时段
        // 次日部分 00:00-02:00 = 2 个时段
        assertEquals(16, slots.size());
        assertEquals(LocalTime.of(23, 0), slots.get(13).start());
        assertEquals(LocalTime.MIDNIGHT, slots.get(13).end());
        assertEquals(LocalTime.MIDNIGHT, slots.get(14).start());
        assertEquals(LocalTime.of(2, 0), slots.get(15).end());
    }

    @Test
    @DisplayName("24 小时营业（open == close）不产生时段，不死循环")
    void shouldHandleAlwaysOpenWithoutInfiniteLoop() {
        List<TimeSlot> slots = TimeSlot.split(
                LocalTime.of(0, 0), LocalTime.of(0, 0), 60);
        assertTrue(slots.isEmpty(), "open == close 时无有效时段");
    }

    @Test
    @DisplayName("重叠判断：左闭右开，相邻时段不重叠")
    void shouldNotTreatAdjacentSlotsAsOverlapping() {
        TimeSlot a = new TimeSlot(LocalTime.of(14, 0), LocalTime.of(15, 0));
        TimeSlot b = new TimeSlot(LocalTime.of(15, 0), LocalTime.of(16, 0));

        assertFalse(a.overlaps(b), "14:00-15:00 与 15:00-16:00 不重叠");
        assertFalse(b.overlaps(a), "对称性");
    }

    @Test
    @DisplayName("重叠判断：部分重叠与完全包含都应检出")
    void shouldDetectPartialAndNestedOverlap() {
        TimeSlot base = new TimeSlot(LocalTime.of(14, 0), LocalTime.of(15, 0));

        // 部分重叠
        assertTrue(base.overlaps(new TimeSlot(LocalTime.of(14, 30), LocalTime.of(15, 30))));
        // 完全包含
        assertTrue(base.overlaps(new TimeSlot(LocalTime.of(14, 15), LocalTime.of(14, 45))));
        // 反向包含
        assertTrue(base.overlaps(new TimeSlot(LocalTime.of(13, 0), LocalTime.of(16, 0))));
        // 不重叠
        assertFalse(base.overlaps(new TimeSlot(LocalTime.of(15, 0), LocalTime.of(16, 0))));
        assertFalse(base.overlaps(new TimeSlot(LocalTime.of(12, 0), LocalTime.of(14, 0))));
    }

    @Test
    @DisplayName("时长计算正确")
    void shouldComputeMinutes() {
        TimeSlot slot = new TimeSlot(LocalTime.of(14, 0), LocalTime.of(15, 30));
        assertEquals(90, slot.minutes());
    }

    @Test
    @DisplayName("contains 判断：含起点不含终点")
    void shouldContainWithLeftClosedRightOpen() {
        TimeSlot slot = new TimeSlot(LocalTime.of(14, 0), LocalTime.of(15, 0));
        assertTrue(slot.contains(LocalTime.of(14, 0)));
        assertTrue(slot.contains(LocalTime.of(14, 59)));
        assertFalse(slot.contains(LocalTime.of(15, 0)));
    }

    @Test
    @DisplayName("参数非法时返回空列表而非抛异常")
    void shouldReturnEmptyOnInvalidInput() {
        assertTrue(TimeSlot.split(null, LocalTime.of(22, 0), 60).isEmpty());
        assertTrue(TimeSlot.split(LocalTime.of(10, 0), null, 60).isEmpty());
        assertTrue(TimeSlot.split(LocalTime.of(10, 0), LocalTime.of(22, 0), 0).isEmpty());
        assertTrue(TimeSlot.split(LocalTime.of(10, 0), LocalTime.of(22, 0), -5).isEmpty());
    }

    // ==================== 跨午夜时段（望京店 10:00-02:00 的尾部时段） ====================

    @Test
    @DisplayName("跨午夜时段时长按次日结束计算：23:00-00:00 为 60 分钟")
    void shouldComputeMinutesAcrossMidnight() {
        assertEquals(60, new TimeSlot(LocalTime.of(23, 0), LocalTime.MIDNIGHT).minutes());
        assertEquals(120, new TimeSlot(LocalTime.of(23, 0), LocalTime.of(1, 0)).minutes());
    }

    @Test
    @DisplayName("跨午夜时段包含判断：23:00-00:00 含 23:30，不含 00:30")
    void shouldContainAcrossMidnight() {
        TimeSlot overnight = new TimeSlot(LocalTime.of(23, 0), LocalTime.MIDNIGHT);

        assertTrue(overnight.contains(LocalTime.of(23, 0)), "含起点");
        assertTrue(overnight.contains(LocalTime.of(23, 59)), "含终点前一刻");
        assertFalse(overnight.contains(LocalTime.MIDNIGHT), "不含终点（右开）");
        assertFalse(overnight.contains(LocalTime.of(0, 30)), "不含次日凌晨");
        assertFalse(overnight.contains(LocalTime.of(22, 59)), "不含前一日");
    }

    @Test
    @DisplayName("跨午夜重叠：23:00-00:00 与 23:30-00:30 冲突，与 00:00-01:00 不冲突")
    void shouldDetectOverlapAcrossMidnight() {
        TimeSlot a = new TimeSlot(LocalTime.of(23, 0), LocalTime.MIDNIGHT);

        assertTrue(a.overlaps(new TimeSlot(LocalTime.of(23, 30), LocalTime.of(0, 30))),
                "23:30-00:30 与 23:00-00:00 在 23:30-24:00 段重叠");
        assertFalse(a.overlaps(new TimeSlot(LocalTime.MIDNIGHT, LocalTime.of(1, 0))),
                "00:00-01:00 与 23:00-00:00 相邻不重叠");
        assertFalse(a.overlaps(new TimeSlot(LocalTime.of(22, 0), LocalTime.of(23, 0))),
                "22:00-23:00 相邻不重叠");
    }

    @Test
    @DisplayName("跨午夜切分必然终止：服务时长超过营业时长时返回空")
    void shouldTerminateWhenServiceLongerThanBusinessHours() {
        // 营业 16 小时却要 20 小时的服务 —— 曾经这里会绕圈死循环直到 OOM
        assertTrue(TimeSlot.split(LocalTime.of(10, 0), LocalTime.of(2, 0), 1200).isEmpty());
        assertTrue(TimeSlot.split(LocalTime.of(10, 0), LocalTime.of(2, 0), 961).isEmpty());
        // 恰好等于营业时长：恰好一个时段
        List<TimeSlot> exact = TimeSlot.split(LocalTime.of(10, 0), LocalTime.of(2, 0), 960);
        assertEquals(1, exact.size());
        assertEquals(LocalTime.of(10, 0), exact.get(0).start());
        assertEquals(LocalTime.of(2, 0), exact.get(0).end());
    }
}
