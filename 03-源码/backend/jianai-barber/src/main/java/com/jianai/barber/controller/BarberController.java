package com.jianai.barber.controller;

import com.jianai.barber.application.BarberApplicationService;
import com.jianai.barber.domain.BarberLevel;
import com.jianai.barber.dto.BarberPageQuery;
import com.jianai.barber.dto.BarberResponse;
import com.jianai.barber.dto.CreateBarberRequest;
import com.jianai.common.result.PageResult;
import com.jianai.common.result.Result;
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
 * 技师 REST 接口。
 *
 * <p><b>权限码（RBAC 第 ② 层）：</b>读操作对顾客公开，
 * 建档/排班/人事变动统一要求 {@code barber:manage}。
 */
@RestController
@RequestMapping("/api/v1/barbers")
@RequiredArgsConstructor
public class BarberController {

    private final BarberApplicationService barberApplicationService;

    /** 创建技师（管理员/店长） */
    @PostMapping
    @PreAuthorize("hasAuthority('barber:manage')")
    public Result<BarberResponse> create(@Valid @RequestBody CreateBarberRequest request) {
        return Result.ok(barberApplicationService.create(request));
    }

    /** 技师详情（公开） */
    @GetMapping("/{id}")
    public Result<BarberResponse> get(@PathVariable Long id) {
        return Result.ok(barberApplicationService.getById(id));
    }

    /** 分页查询（管理端） */
    @GetMapping
    @PreAuthorize("hasAuthority('barber:manage')")
    public Result<PageResult<BarberResponse>> page(@Valid BarberPageQuery query) {
        return Result.ok(barberApplicationService.page(query));
    }

    /** 查询某门店下可预约的技师（顾客端选择技师，公开） */
    @GetMapping("/bookable")
    public Result<List<BarberResponse>> listBookable(@RequestParam(required = false) Long storeId) {
        return Result.ok(barberApplicationService.listBookable(storeId));
    }

    /** 上岗 */
    @PostMapping("/{id}/clock-in")
    @PreAuthorize("hasAuthority('barber:manage')")
    public Result<Void> clockIn(@PathVariable Long id) {
        barberApplicationService.clockIn(id);
        return Result.ok();
    }

    /** 下班 */
    @PostMapping("/{id}/clock-out")
    @PreAuthorize("hasAuthority('barber:manage')")
    public Result<Void> clockOut(@PathVariable Long id) {
        barberApplicationService.clockOut(id);
        return Result.ok();
    }

    /** 离职 */
    @PostMapping("/{id}/resign")
    @PreAuthorize("hasAuthority('barber:manage')")
    public Result<Void> resign(@PathVariable Long id) {
        barberApplicationService.resign(id);
        return Result.ok();
    }

    /** 晋升职级 */
    @PostMapping("/{id}/promote")
    @PreAuthorize("hasAuthority('barber:manage')")
    public Result<BarberResponse> promote(@PathVariable Long id,
                                         @RequestParam BarberLevel level) {
        return Result.ok(barberApplicationService.promote(id, level));
    }
}
