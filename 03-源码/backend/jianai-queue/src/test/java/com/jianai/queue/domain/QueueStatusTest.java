package com.jianai.queue.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 排队号状态机测试（C2 复杂度场景）—— 与 {@code AppointmentStatusTest} 同构。
 *
 * <p>验证 5 态枚举的迁移合法性矩阵：{@code WAITING → CALLING → SERVING → DONE}，
 * 叫号中可跳回等待（未达 2 次）或标记跳过（达 2 次），终态无出边。
 */
class QueueStatusTest {

    @Test
    @DisplayName("Happy Path：等待 → 叫号 → 服务 → 完成")
    void shouldAllowHappyPath() {
        assertTrue(QueueStatus.WAITING.canTransitionTo(QueueStatus.CALLING));
        assertTrue(QueueStatus.CALLING.canTransitionTo(QueueStatus.SERVING));
        assertTrue(QueueStatus.SERVING.canTransitionTo(QueueStatus.DONE));
    }

    @Test
    @DisplayName("叫号中可回队尾（第 1 次跳过）或标记跳过（第 2 次）")
    void shouldAllowSkipFromCalling() {
        assertTrue(QueueStatus.CALLING.canTransitionTo(QueueStatus.WAITING),
                "第 1 次跳过：回队尾继续等");
        assertTrue(QueueStatus.CALLING.canTransitionTo(QueueStatus.SKIPPED),
                "第 2 次跳过：视为放弃");
    }

    @Test
    @DisplayName("等待中不能被开始服务/完成（必须经叫号）")
    void shouldNotAllowSkippingCall() {
        assertFalse(QueueStatus.WAITING.canTransitionTo(QueueStatus.SERVING));
        assertFalse(QueueStatus.WAITING.canTransitionTo(QueueStatus.DONE));
        assertFalse(QueueStatus.WAITING.canTransitionTo(QueueStatus.SKIPPED),
                "还没被叫过号，不存在爽约");
    }

    @Test
    @DisplayName("服务中不能跳回等待/被跳过（人已在座位上）")
    void shouldNotAllowBacktrackFromServing() {
        assertFalse(QueueStatus.SERVING.canTransitionTo(QueueStatus.WAITING));
        assertFalse(QueueStatus.SERVING.canTransitionTo(QueueStatus.CALLING));
        assertFalse(QueueStatus.SERVING.canTransitionTo(QueueStatus.SKIPPED));
    }

    @Test
    @DisplayName("终态（DONE/SKIPPED）无任何出边")
    void shouldNotAllowTransitionsFromTerminal() {
        for (QueueStatus target : QueueStatus.values()) {
            assertFalse(QueueStatus.DONE.canTransitionTo(target),
                    "已完成不可再迁移到 " + target);
            assertFalse(QueueStatus.SKIPPED.canTransitionTo(target),
                    "已跳过不可再迁移到 " + target);
        }
    }

    @Test
    @DisplayName("isTerminal 只认 DONE 与 SKIPPED")
    void shouldMarkTerminalStates() {
        assertTrue(QueueStatus.DONE.isTerminal());
        assertTrue(QueueStatus.SKIPPED.isTerminal());
        assertFalse(QueueStatus.WAITING.isTerminal());
        assertFalse(QueueStatus.CALLING.isTerminal());
        assertFalse(QueueStatus.SERVING.isTerminal());
    }

    @Test
    @DisplayName("状态码与数据字典一致：1 等待 / 2 叫号 / 3 服务 / 4 完成 / 5 跳过")
    void shouldMapStatusCode() {
        assertEquals(1, QueueStatus.WAITING.getCode());
        assertEquals(2, QueueStatus.CALLING.getCode());
        assertEquals(3, QueueStatus.SERVING.getCode());
        assertEquals(4, QueueStatus.DONE.getCode());
        assertEquals(5, QueueStatus.SKIPPED.getCode());
        assertEquals(QueueStatus.WAITING, QueueStatus.fromCode(1));
        assertEquals(QueueStatus.SKIPPED, QueueStatus.fromCode(5));
    }

    @Test
    @DisplayName("未知状态码按 SKIPPED 处理（fail-safe：宁可失效不占队列）")
    void shouldFallbackToSkippedForUnknownCode() {
        assertEquals(QueueStatus.SKIPPED, QueueStatus.fromCode(99));
        assertEquals(QueueStatus.SKIPPED, QueueStatus.fromCode(null));
    }
}
