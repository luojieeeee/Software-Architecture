package com.jianai.queue.controller;

import com.jianai.common.result.Result;
import com.jianai.queue.application.QueueApplicationService;
import com.jianai.queue.dto.CheckinRequest;
import com.jianai.queue.dto.QueueResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 排队叫号 REST 接口。
 *
 * <p><b>权限码（RBAC 第 ② 层）：</b>每个方法上的 {@code @PreAuthorize} 声明所需权限码，
 * 与 V7 种子数据中 {@code t_sys_role_perm} 的分配对应。
 *
 * <p><b>取消/叫号用 POST 而非 DELETE：</b>它们是<b>状态迁移</b>（CALLING/SKIPPED 等），
 * 不是删除记录，排队历史必须可追溯。
 */
@RestController
@RequestMapping("/api/v1/queue")
@RequiredArgsConstructor
public class QueueController {

    private final QueueApplicationService queueApplicationService;

    /** 到店签到入队（顾客自签或店员代散客登记） */
    @PostMapping("/checkin")
    @PreAuthorize("hasAuthority('queue:checkin')")
    public Result<QueueResponse> checkin(@Valid @RequestBody CheckinRequest request) {
        return Result.ok(queueApplicationService.checkin(request));
    }

    /** 查询当前活跃队列（顾客看进度、店员看本店/本人队列） */
    @GetMapping
    @PreAuthorize("hasAuthority('queue:read')")
    public Result<List<QueueResponse>> getQueue(@RequestParam(required = false) Long storeId) {
        return Result.ok(queueApplicationService.getQueue(storeId));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<QueueResponse> mine() {
        return Result.ok(queueApplicationService.getMyTicket());
    }

    @GetMapping("/service-records")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','BARBER')")
    public Result<List<com.jianai.queue.domain.ServiceHistoryEntry>> serviceRecords(
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate date) {
        return Result.ok(queueApplicationService.serviceHistory(storeId, date));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAuthority('queue:call')")
    public Result<QueueResponse> start(@PathVariable Long id, @RequestParam(required = false) Integer minutes,
                                       @RequestParam(required = false) Long serviceId) {
        if (serviceId == null) throw new com.jianai.common.exception.BizException(
                com.jianai.common.exception.ErrorCode.BAD_REQUEST, "请选择现有服务项目，以便生成结算订单");
        return Result.ok(queueApplicationService.startWalkInProject(id, serviceId));
    }

    @PostMapping("/{id}/finish")
    @PreAuthorize("hasAuthority('queue:call')")
    public Result<QueueResponse> finish(@PathVariable Long id) {
        return Result.ok(queueApplicationService.finishWalkIn(id));
    }

    /** 叫号：WAITING → CALLING */
    @PostMapping("/{id}/call")
    @PreAuthorize("hasAuthority('queue:call')")
    public Result<QueueResponse> call(@PathVariable Long id) {
        return Result.ok(queueApplicationService.call(id));
    }

    /** 跳过：被叫号却不在场（第 2 次自动标记爽约） */
    @PostMapping("/{id}/skip")
    @PreAuthorize("hasAuthority('queue:skip')")
    public Result<QueueResponse> skip(@PathVariable Long id) {
        return Result.ok(queueApplicationService.skip(id));
    }
}
