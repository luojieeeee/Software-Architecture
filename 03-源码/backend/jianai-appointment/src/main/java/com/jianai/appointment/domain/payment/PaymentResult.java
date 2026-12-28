package com.jianai.appointment.domain.payment;

/**
 * 支付网关调用结果（值对象）。
 *
 * @param success   是否成功
 * @param channelNo 渠道流水号（本地模拟以 {@code MOCK} 前缀）
 */
public record PaymentResult(boolean success, String channelNo) {
}
