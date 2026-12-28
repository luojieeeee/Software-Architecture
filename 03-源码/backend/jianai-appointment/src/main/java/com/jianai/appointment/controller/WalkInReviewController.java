package com.jianai.appointment.controller;

import com.jianai.appointment.application.review.ReviewApplicationService;
import com.jianai.appointment.dto.WalkInReviewRequest;
import com.jianai.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/walk-in-reviews")
public class WalkInReviewController {
    private final ReviewApplicationService reviews;

    @GetMapping("/{token}")
    public Result<Map<String,Object>> receipt(@PathVariable String token) { return Result.ok(reviews.receipt(token)); }

    @PostMapping("/{token}")
    public Result<Void> review(@PathVariable String token, @Valid @RequestBody WalkInReviewRequest request) {
        reviews.reviewReceipt(token, request);
        return Result.ok();
    }
}
