package com.jianai.queue.application;

import com.jianai.queue.domain.QueueStatus;
import com.jianai.queue.domain.QueueTicket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 排队号聚合根测试 —— 验证状态机内聚与 skip 计数规则。
 */
class QueueTicketTest {

    private static final LocalDate BIZ_DATE = LocalDate.of(2026, 10, 25);

    private QueueTicket newTicket() {
        return QueueTicket.create("A001", 1L, 1L, 100L, null, 1, BIZ_DATE);
    }

    @Test
    @DisplayName("创建后为等待中，skipCount=0，签到时间为当前")
    void shouldCreateAsWaiting() {
        QueueTicket t = newTicket();
        assertEquals(QueueStatus.WAITING, t.getStatus());
        assertEquals(0, t.getSkipCount());
        assertEquals(1, t.getSeqNo());
        assertEquals(BIZ_DATE, t.getBizDate());
        assertNotNull(t.getCheckinAt());
        assertTrue(isActive(t), "等待中属于活跃队列");
    }

    @Test
    @DisplayName("bizDate 传 null 时按今天兜底（不产生无日期的脏数据）")
    void shouldDefaultBizDateToToday() {
        QueueTicket t = QueueTicket.create("A001", 1L, 1L, null, null, 1, null);
        assertEquals(LocalDate.now(), t.getBizDate());
    }

    @Test
    @DisplayName("完整生命周期：等待 → 叫号 → 服务 → 完成")
    void shouldWalkThroughHappyPath() {
        QueueTicket t = newTicket();
        QueueTicketWorkflow.transition(t, QueueStatus.CALLING);
        assertEquals(QueueStatus.CALLING, t.getStatus());
        QueueTicketWorkflow.transition(t, QueueStatus.SERVING);
        assertEquals(QueueStatus.SERVING, t.getStatus());
        QueueTicketWorkflow.transition(t, QueueStatus.DONE);
        assertEquals(QueueStatus.DONE, t.getStatus());
        assertTrue(t.getStatus().isTerminal());
        assertFalse(isActive(t), "完成后退出了活跃队列");
    }

    @Test
    @DisplayName("第 1 次跳过回队尾（WAITING），skipCount=1")
    void shouldGoBackToWaitingOnFirstSkip() {
        QueueTicket t = newTicket();
        QueueTicketWorkflow.transition(t, QueueStatus.CALLING);
        QueueTicketWorkflow.skip(t, false);
        assertEquals(QueueStatus.WAITING, t.getStatus());
        assertEquals(1, t.getSkipCount());
        assertTrue(isActive(t), "跳回队尾仍在排队");
    }

    @Test
    @DisplayName("第 2 次跳过标记 SKIPPED 终态（爽约）")
    void shouldMarkSkippedOnSecondSkip() {
        QueueTicket t = newTicket();
        QueueTicketWorkflow.transition(t, QueueStatus.CALLING);
        QueueTicketWorkflow.skip(t, false); // 第 1 次 → 回队尾
        QueueTicketWorkflow.transition(t, QueueStatus.CALLING); // 再次被叫号
        QueueTicketWorkflow.skip(t, false); // 第 2 次 → 爽约
        assertEquals(QueueStatus.SKIPPED, t.getStatus());
        assertEquals(2, t.getSkipCount());
        assertFalse(isActive(t), "爽约后释放队列");
    }

    @Test
    @DisplayName("非法迁移抛 IllegalStateException（状态机不可绕过）")
    void shouldRejectIllegalTransition() {
        QueueTicket t = newTicket();
        // 等待中不能直接开始服务（未经叫号）
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> QueueTicketWorkflow.transition(t, QueueStatus.SERVING));
        assertTrue(ex.getMessage().contains("排队状态不允许迁移"));
        // 等待中不能跳过（未被叫号）
        assertThrows(IllegalStateException.class, () -> QueueTicketWorkflow.skip(t, false));
        // 终态不能再迁移
        QueueTicketWorkflow.transition(t, QueueStatus.CALLING);
        QueueTicketWorkflow.transition(t, QueueStatus.SERVING);
        QueueTicketWorkflow.transition(t, QueueStatus.DONE);
        assertThrows(IllegalStateException.class, () -> QueueTicketWorkflow.transition(t, QueueStatus.CALLING));
    }

    @Test
    @DisplayName("restore 还原全部字段（含 id/version/审计字段）")
    void shouldRestoreFromPersistence() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 24, 17, 0);
        QueueTicket t = QueueTicket.restore(
                42L, "A007", 1L, 4L, 100L, "AP20261024170000", 7,
                BIZ_DATE, QueueStatus.CALLING, 1, now, 3, now, now);
        assertEquals(42L, t.getId());
        assertEquals("A007", t.getTicketNo());
        assertEquals(QueueStatus.CALLING, t.getStatus());
        assertEquals(1, t.getSkipCount());
        assertEquals(3, t.getVersion());
        assertEquals("AP20261024170000", t.getAppointmentNo());
    }

    @Test
    @DisplayName("restore 时 status 为 null 按 SKIPPED 兜底（fail-safe）")
    void shouldFallbackToSkippedWhenStatusNull() {
        QueueTicket t = QueueTicket.restore(
                1L, "A001", 1L, 1L, null, null, 1, BIZ_DATE,
                null, 0, LocalDateTime.now(), 0, null, null);
        assertEquals(QueueStatus.SKIPPED, t.getStatus());
    }

    @Test
    @DisplayName("参数缺失时快速失败（票号/门店/技师不可为空）")
    void shouldRejectInvalidCreateArgs() {
        assertThrows(IllegalArgumentException.class,
                () -> QueueTicket.create("  ", 1L, 1L, null, null, 1, BIZ_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> QueueTicket.create("A001", null, 1L, null, null, 1, BIZ_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> QueueTicket.create("A001", 1L, null, null, null, 1, BIZ_DATE));
    }
    private boolean isActive(QueueTicket ticket) {
        return ticket.getStatus() == QueueStatus.WAITING || ticket.getStatus() == QueueStatus.CALLING;
    }
}
