package com.jianai.appointment.controller;

import com.jianai.appointment.application.review.ReviewApplicationService;
import com.jianai.appointment.dto.CreateReviewRequest;
import com.jianai.appointment.dto.ReviewResponse;
import com.jianai.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 评价 REST 接口（review 域，FR-06）。
 *
 * <p>权限码（RBAC 第 ② 层，与 V15 种子对应）：
 * <ul>
 *   <li>{@code review:create} —— 发表评价（仅顾客本人、已完成预约）</li>
 *   <li>{@code review:read}   —— 查看评价（全员，但管理端按本店过滤）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewApplicationService reviewApplicationService;

    /** 创建评价 */
    @PostMapping
    @PreAuthorize("hasAuthority('review:create')")
    public Result<ReviewResponse> create(@Valid @RequestBody CreateReviewRequest request) {
        return Result.ok(reviewApplicationService.create(request));
    }

    /** 按技师查询评价 */
    @GetMapping
    @PreAuthorize("hasAuthority('review:read')")
    public Result<List<ReviewResponse>> listByBarber(@RequestParam Long barberId) {
        return Result.ok(reviewApplicationService.listByBarber(barberId));
    }
}
