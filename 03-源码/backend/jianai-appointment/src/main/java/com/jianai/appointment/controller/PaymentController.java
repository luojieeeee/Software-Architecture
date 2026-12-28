package com.jianai.appointment.controller;

import com.jianai.appointment.application.payment.PaymentApplicationService;
import com.jianai.appointment.dto.PaymentResponse;
import com.jianai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 支付 REST 接口（payment 域）。
 *
 * <p>权限码（RBAC 第 ② 层，与 V14 种子对应）：
 * <ul>
 *   <li>{@code payment:read}  —— 查询支付单（顾客查本人 / 管理查本店）</li>
 *   <li>{@code payment:pay}   —— 模拟支付（顾客本人 / 店员代付）</li>
 *   <li>{@code payment:refund}—— 退款（管理员 / 店长）</li>
 * </ul>
 *
 * <p>{@code /callback} 为管理员触发的模拟支付回调。
 */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentApplicationService paymentApplicationService;

    /** 按预约查询支付单 */
    @GetMapping
    @PreAuthorize("hasAuthority('payment:read')")
    public Result<PaymentResponse> getByAppointment(@RequestParam Long appointmentId) {
        return Result.ok(paymentApplicationService.getByAppointment(appointmentId));
    }

    /** 模拟支付 */
    @PostMapping("/{id}/pay")
    @PreAuthorize("hasAuthority('payment:pay')")
    public Result<PaymentResponse> pay(@PathVariable Long id, @RequestParam(required = false) Integer payType) {
        return Result.ok(paymentApplicationService.pay(id, payType));
    }

    /** 退款 */
    @PostMapping("/{id}/refund")
    @PreAuthorize("hasAuthority('payment:refund')")
    public Result<PaymentResponse> refund(@PathVariable Long id) {
        return Result.ok(paymentApplicationService.refund(id));
    }

    /** 支付网关回调（预留，演示异步回调形态） */
    @PostMapping("/callback")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> callback(@RequestParam Long appointmentId,
                                 @RequestParam boolean success) {
        paymentApplicationService.callback(appointmentId, success);
        return Result.ok();
    }
}
