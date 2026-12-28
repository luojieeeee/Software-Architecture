package com.jianai.appointment.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 预约状态机单元测试（C2 复杂度场景的验证）。
 *
 * <p><b>为什么这些测试重要：</b>状态机是预约模块最容易出 bug 的地方 ——
 * 「已取消的预约又被确认」这类错误在集成测试里很难构造，
 * 但单元测试可以逐个迁移路径穷举。
 *
 * <p>本测试**不需要数据库**，纯内存运行，这也是四层架构
 * 「domain 层可脱离容器测试」的直接收益。
 */
class AppointmentStatusTest {

    @Test
    void awaitingPaymentOnlyTransitionsToCompleted() {
        assertTrue(AppointmentStatus.IN_SERVICE.canTransitionTo(AppointmentStatus.AWAITING_PAYMENT));
        assertFalse(AppointmentStatus.AWAITING_PAYMENT.isTerminal());
        for (AppointmentStatus target : AppointmentStatus.values()) {
            assertEquals(target == AppointmentStatus.COMPLETED,
                    AppointmentStatus.AWAITING_PAYMENT.canTransitionTo(target));
        }
    }

    @Test
    @DisplayName("合法迁移：PENDING → CONFIRMED → IN_SERVICE → COMPLETED")
    void shouldAllowHappyPath() {
        assertTrue(AppointmentStatus.PENDING.canTransitionTo(AppointmentStatus.CONFIRMED));
        assertTrue(AppointmentStatus.CONFIRMED.canTransitionTo(AppointmentStatus.IN_SERVICE));
        assertTrue(AppointmentStatus.IN_SERVICE.canTransitionTo(AppointmentStatus.COMPLETED));
    }

    @Test
    @DisplayName("合法迁移：PENDING/CONFIRMED 均可取消")
    void shouldAllowCancelFromEarlyStates() {
        assertTrue(AppointmentStatus.PENDING.canTransitionTo(AppointmentStatus.CANCELED));
        assertTrue(AppointmentStatus.CONFIRMED.canTransitionTo(AppointmentStatus.CANCELED));
    }

    @Test
    @DisplayName("非法迁移：服务中不能取消")
    void shouldRejectCancelAfterServiceStarted() {
        assertFalse(AppointmentStatus.IN_SERVICE.canTransitionTo(AppointmentStatus.CANCELED),
                "服务已开始，不能取消 —— 只能走完成或退款流程");
    }

    @Test
    @DisplayName("非法迁移：待确认不能直接跳到服务中")
    void shouldRejectSkippingConfirm() {
        assertFalse(AppointmentStatus.PENDING.canTransitionTo(AppointmentStatus.IN_SERVICE),
                "必须经门店确认才能开始服务");
    }

    @Test
    @DisplayName("非法迁移：终态不可再变更")
    void shouldRejectAnyTransitionFromTerminalStates() {
        for (AppointmentStatus terminal : new AppointmentStatus[]{
                AppointmentStatus.COMPLETED,
                AppointmentStatus.CANCELED,
                AppointmentStatus.NO_SHOW}) {
            assertTrue(terminal.isTerminal(), terminal + " 应为终态");
            for (AppointmentStatus target : AppointmentStatus.values()) {
                assertFalse(terminal.canTransitionTo(target),
                        terminal + " → " + target + " 应被拒绝");
            }
        }
    }

    @Test
    @DisplayName("合法迁移：爽约可从已确认或待确认来（仅服务中不可爽约）")
    void shouldAllowNoShowFromConfirmedOrPending() {
        assertTrue(AppointmentStatus.CONFIRMED.canTransitionTo(AppointmentStatus.NO_SHOW),
                "已确认未到店 → 爽约");
        assertTrue(AppointmentStatus.PENDING.canTransitionTo(AppointmentStatus.NO_SHOW),
                "已下单未到店且未取消 → 爽约（避免 PENDING 预约卡死无法释放时段）");
        assertFalse(AppointmentStatus.IN_SERVICE.canTransitionTo(AppointmentStatus.NO_SHOW),
                "人都在店里做服务了，不可能爽约");
    }

    @Test
    @DisplayName("状态码与枚举可互相转换")
    void shouldConvertBetweenCodeAndEnum() {
        for (AppointmentStatus status : AppointmentStatus.values()) {
            assertEquals(status, AppointmentStatus.fromCode(status.getCode()));
        }
        assertNull(AppointmentStatus.fromCode(99), "未知码值应返回 null");
    }

    @Test
    @DisplayName("预约状态机包含七种状态")
    void shouldHaveExactlySevenStates() {
        // 退款属支付单生命周期，不属于预约状态（04-数据架构视图.md §4.6.3）
        assertEquals(7, AppointmentStatus.values().length);
        assertDoesNotThrow(() -> {
            for (AppointmentStatus s : AppointmentStatus.values()) {
                if ("REFUNDED".equals(s.name())) {
                    throw new AssertionError("不应存在 REFUNDED 状态");
                }
            }
        });
    }
}
