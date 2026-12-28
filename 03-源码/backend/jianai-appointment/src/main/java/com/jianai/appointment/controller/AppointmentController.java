package com.jianai.appointment.controller;

import com.jianai.appointment.application.AppointmentApplicationService;
import com.jianai.appointment.application.SlotAvailabilityService;
import com.jianai.appointment.domain.AvailableSlots;
import com.jianai.appointment.dto.AppointmentPageQuery;
import com.jianai.appointment.dto.AppointmentResponse;
import com.jianai.appointment.dto.CreateAppointmentRequest;
import com.jianai.appointment.dto.CancelAppointmentRequest;
import com.jianai.appointment.dto.AvailableSlotsResponse;
import com.jianai.common.result.PageResult;
import com.jianai.common.result.Result;
import com.jianai.queue.dto.QueueResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 预约 REST 接口。
 *
 * <p><b>顾客端入口：</b>
 * <ul>
 *   <li>{@code GET  /available-slots} —— 选服务后查可约时段</li>
 *   <li>{@code POST /}                 —— 提交预约</li>
 *   <li>{@code GET  /my}               —— 「我的预约」列表</li>
 * </ul>
 *
 * <p><b>管理端入口：</b>分页查询 + 确认/取消/开始服务/完成/标记爽约。
 *
 * <p><b>为什么取消用 POST 而非 DELETE：</b>取消是<b>状态迁移</b>
 * （CANCELED 是终态之一），不是删除记录。预约历史必须可追溯，
 * 用 DELETE 会诱导实现者去做物理删除。
 *
 * <p><b>权限码（RBAC 第 ② 层）：</b>每个方法上的 {@code @PreAuthorize}
 * 声明所需权限码，与 V3 种子数据中 {@code t_sys_role_perm} 的分配对应。
 * 可约时段查询为公开接口（未登录也要能浏览），故不标注。
 */
@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentApplicationService appointmentApplicationService;

    private final SlotAvailabilityService slotAvailabilityService;
    private final com.jianai.appointment.application.WalkInOrderService walkIns;

    @PostMapping("/walk-in/{ticketId}/settlement")
    @PreAuthorize("hasAuthority('payment:pay')")
    public Result<AppointmentResponse> restoreSettlement(@PathVariable Long ticketId) {
        return Result.ok(walkIns.restoreSettlement(ticketId));
    }

    @GetMapping("/{id}/reschedule-slots")
    @PreAuthorize("hasAuthority('appointment:read')")
    public Result<AvailableSlotsResponse> rescheduleSlots(@PathVariable Long id, @RequestParam Long barberId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(AvailableSlotsResponse.from(appointmentApplicationService.rescheduleSlots(id, barberId, date)));
    }

    @PostMapping("/{id}/reschedule")
    @PreAuthorize("hasAuthority('appointment:cancel')")
    public Result<AppointmentResponse> reschedule(@PathVariable Long id,
            @Valid @RequestBody com.jianai.appointment.dto.RescheduleRequest request) {
        return Result.ok(appointmentApplicationService.reschedule(id, request));
    }

    // ==================== 顾客端 ====================

    /** 查询可约时段（顾客选择服务与技师后）—— 公开接口，无需登录 */
    @GetMapping("/available-slots")
    public Result<AvailableSlotsResponse> availableSlots(
            @RequestParam Long storeId,
            @RequestParam Long barberId,
            @RequestParam Long serviceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        AvailableSlots slots = slotAvailabilityService.getAvailableSlots(
                storeId, barberId, serviceId, date);
        return Result.ok(AvailableSlotsResponse.from(slots));
    }

    /** 创建预约（核心接口，三层防超卖在此生效） */
    @PostMapping
    @PreAuthorize("hasAuthority('appointment:create')")
    public Result<AppointmentResponse> create(
            @Valid @RequestBody CreateAppointmentRequest request) {
        return Result.ok(appointmentApplicationService.create(request));
    }

    /** 我的预约列表 */
    @GetMapping("/my")
    @PreAuthorize("hasAuthority('appointment:list')")
    public Result<List<AppointmentResponse>> myAppointments(@RequestParam Long memberId) {
        return Result.ok(appointmentApplicationService.listMyAppointments(memberId));
    }

    // ==================== 查询 ====================

    /** 预约详情 */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('appointment:read')")
    public Result<AppointmentResponse> get(@PathVariable Long id) {
        return Result.ok(appointmentApplicationService.getById(id));
    }

    /** 按单号查询 */
    @GetMapping("/by-no")
    @PreAuthorize("hasAuthority('appointment:read')")
    public Result<AppointmentResponse> getByNo(@RequestParam String appointmentNo) {
        return Result.ok(appointmentApplicationService.getByNo(appointmentNo));
    }

    /** 分页查询（管理端） */
    @GetMapping
    @PreAuthorize("hasAuthority('appointment:list')")
    public Result<PageResult<AppointmentResponse>> page(@Valid AppointmentPageQuery query) {
        return Result.ok(appointmentApplicationService.page(query));
    }

    // ==================== 状态迁移（C2） ====================

    /** 确认预约 */
    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('appointment:confirm')")
    public Result<AppointmentResponse> confirm(@PathVariable Long id) {
        return Result.ok(appointmentApplicationService.confirm(id));
    }

    /** 取消预约 */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('appointment:cancel')")
    public Result<AppointmentResponse> cancel(@PathVariable Long id,
                                              @Valid @RequestBody CancelAppointmentRequest request) {
        return Result.ok(appointmentApplicationService.cancel(id, request.getReason()));
    }

    @PostMapping("/{id}/checkin")
    @PreAuthorize("hasAuthority('queue:checkin')")
    public Result<QueueResponse> checkin(@PathVariable Long id) {
        return Result.ok(QueueResponse.from(appointmentApplicationService.checkin(id)));
    }

    /** 开始服务（到店） */
    @PostMapping("/{id}/start-service")
    @PreAuthorize("hasAuthority('appointment:arrive')")
    public Result<AppointmentResponse> startService(@PathVariable Long id) {
        return Result.ok(appointmentApplicationService.startService(id));
    }

    /** 完成服务 */
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('appointment:complete')")
    public Result<AppointmentResponse> complete(@PathVariable Long id) {
        return Result.ok(appointmentApplicationService.complete(id));
    }

    /** 标记爽约（店长/技师） */
    @PostMapping("/{id}/no-show")
    @PreAuthorize("hasAnyAuthority('appointment:confirm', 'appointment:arrive')")
    public Result<AppointmentResponse> markNoShow(@PathVariable Long id) {
        return Result.ok(appointmentApplicationService.markNoShow(id));
    }
}
