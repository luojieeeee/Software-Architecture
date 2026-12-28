package com.jianai.service.controller;

import com.jianai.common.result.Result;
import com.jianai.service.application.ServiceItemApplicationService;
import com.jianai.service.dto.ServiceItemResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 服务项目 REST 接口。
 *
 * <p><b>权限码（RBAC 第 ② 层）：</b>读操作对顾客公开，
 * 建档与上下架统一要求 {@code service:manage}。
 */
@RestController
@RequestMapping("/api/v1/services")
@RequiredArgsConstructor
public class ServiceItemController {

    private final ServiceItemApplicationService serviceItemApplicationService;

    /** 创建服务项目（管理员） */
    @PostMapping
    @PreAuthorize("hasAuthority('service:manage')")
    public Result<ServiceItemResponse> create(
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam BigDecimal price,
            @RequestParam int durationMinutes,
            @RequestParam(required = false) String description) {
        return Result.ok(serviceItemApplicationService.create(
                code, name, categoryId, price, durationMinutes, description));
    }

    /** 服务项目详情（公开） */
    @GetMapping("/{id}")
    public Result<ServiceItemResponse> get(@PathVariable Long id) {
        return Result.ok(serviceItemApplicationService.getById(id));
    }

    /** 查询所有上架中的服务项目（顾客端选择服务，公开） */
    @GetMapping("/on-sale")
    public Result<List<ServiceItemResponse>> listOnSale() {
        return Result.ok(serviceItemApplicationService.listOnSale());
    }

    /** 下架（管理员） */
    @PostMapping("/{id}/off-sale")
    @PreAuthorize("hasAuthority('service:manage')")
    public Result<Void> takeOffSale(@PathVariable Long id) {
        serviceItemApplicationService.takeOffSale(id);
        return Result.ok();
    }

    /** 上架（管理员） */
    @PostMapping("/{id}/on-sale")
    @PreAuthorize("hasAuthority('service:manage')")
    public Result<Void> putOnSale(@PathVariable Long id) {
        serviceItemApplicationService.putOnSale(id);
        return Result.ok();
    }
}
