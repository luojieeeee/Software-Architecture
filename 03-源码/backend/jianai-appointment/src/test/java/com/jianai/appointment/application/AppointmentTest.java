package com.jianai.appointment.application;

import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentCancelledEvent;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.common.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 预约工作流的创建和状态流转测试。
 */
class AppointmentTest {

    private static final LocalDate DATE = LocalDate.of(2026, 10, 25);

    private Appointment newAppointment(LocalTime start, int serviceMinutes) {
        return AppointmentWorkflow.create(
                "AP20261024140001",
                1L, 10L, 100L, 5L,
                DATE, start, serviceMinutes,
                Money.of("68.00"));
    }

    @Test
    @DisplayName("创建后为待确认状态，结束时间 = 开始 + 服务时长")
    void shouldCreateAsPending() {
        Appointment a = newAppointment(LocalTime.of(14, 0), 60);
        assertEquals(AppointmentStatus.PENDING, a.getStatus());
        assertEquals(LocalTime.of(15, 0), a.getEndTime());
        assertEquals(Money.of("68.00"), a.getPayAmount());
    }

    @Test
    @DisplayName("完整生命周期：待确认 → 已确认 → 服务中 → 已完成")
    void shouldWalkThroughHappyPath() {
        Appointment a = newAppointment(LocalTime.of(14, 0), 60);
        AppointmentWorkflow.transition(a, AppointmentStatus.CONFIRMED);
        assertEquals(AppointmentStatus.CONFIRMED, a.getStatus());
        AppointmentWorkflow.transition(a, AppointmentStatus.IN_SERVICE);
        assertEquals(AppointmentStatus.IN_SERVICE, a.getStatus());
        AppointmentWorkflow.transition(a, AppointmentStatus.COMPLETED);
        assertEquals(AppointmentStatus.COMPLETED, a.getStatus());
    }

    @Test
    @DisplayName("非法状态迁移抛 IllegalStateException，而非静默成功")
    void shouldThrowOnIllegalTransition() {
        Appointment a = newAppointment(LocalTime.of(14, 0), 60);

        // 待确认不能直接开始服务
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> AppointmentWorkflow.transition(a, AppointmentStatus.IN_SERVICE));
        assertTrue(ex.getMessage().contains("待确认"), "错误信息应说明当前状态: " + ex.getMessage());

        // 状态未被非法修改
        assertEquals(AppointmentStatus.PENDING, a.getStatus());
    }

    @Test
    @DisplayName("取消必须填原因，且记录原因")
    void shouldRequireCancelReason() {
        Appointment a = newAppointment(LocalTime.of(14, 0), 60);

        assertThrows(IllegalArgumentException.class, () -> AppointmentWorkflow.cancel(a, null));
        assertThrows(IllegalArgumentException.class, () -> AppointmentWorkflow.cancel(a, "   "));

        AppointmentWorkflow.cancel(a, "临时有事");
        assertEquals(AppointmentStatus.CANCELED, a.getStatus());
        assertEquals("临时有事", a.getCancelReason());
    }

    @Test
    @DisplayName("服务中不能取消")
    void shouldNotAllowCancelAfterServiceStarted() {
        Appointment a = newAppointment(LocalTime.of(14, 0), 60);
        AppointmentWorkflow.transition(a, AppointmentStatus.CONFIRMED);
        AppointmentWorkflow.transition(a, AppointmentStatus.IN_SERVICE);
        assertThrows(IllegalStateException.class, () -> AppointmentWorkflow.cancel(a, "改变主意"));
    }

    @Test
    @DisplayName("取消时产生 AppointmentCancelledEvent 领域事件")
    void shouldRegisterCancelledEvent() {
        Appointment a = newAppointment(LocalTime.of(14, 0), 60);
        AppointmentCancelledEvent event = AppointmentWorkflow.cancel(a, "改变主意");
        assertEquals("改变主意", event.reason());
        assertEquals(a.getAppointmentNo(), event.appointmentNo());
        assertThrows(IllegalStateException.class, () -> AppointmentWorkflow.cancel(a, "重复取消"));
    }

    @Test
    @DisplayName("创建参数缺失时抛 IllegalArgumentException")
    void shouldRejectInvalidCreation() {
        assertThrows(IllegalArgumentException.class, () ->
                AppointmentWorkflow.create("AP1", null, 10L, 100L, 5L, DATE,
                        LocalTime.of(14, 0), 60, Money.zero()));
        assertThrows(IllegalArgumentException.class, () ->
                AppointmentWorkflow.create("AP1", 1L, 10L, 100L, 5L, null,
                        LocalTime.of(14, 0), 60, Money.zero()));
        assertThrows(IllegalArgumentException.class, () ->
                AppointmentWorkflow.create("AP1", 1L, 10L, 100L, 5L, DATE,
                        LocalTime.of(14, 0), 0, Money.zero()));
        assertThrows(IllegalArgumentException.class, () ->
                AppointmentWorkflow.create("AP1", 1L, 10L, 100L, 5L, DATE,
                        null, 60, Money.zero()));
    }

    @Test
    @DisplayName("payAmount 为 null 时兜底为零元，不抛 NPE")
    void shouldDefaultNullAmountToZero() {
        Appointment a = AppointmentWorkflow.create("AP1", 1L, 10L, 100L, 5L, DATE,
                LocalTime.of(14, 0), 60, null);
        assertTrue(a.getPayAmount().isZero());
    }
}
