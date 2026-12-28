package com.jianai.appointment.domain.payment;

import com.jianai.common.domain.Money;

/**
 * 支付网关端口（ADR-010：支付与通知对接采用接口抽象 + 本地模拟实现）。
 *
 * <p><b>为什么是端口而非具体实现：</b>需求明确「不做真实支付」，本期用
 * 当前使用本地模拟适配器；将来接入微信/支付宝只需新增一个
 * 实现并替换 Bean，业务层（{@code PaymentApplicationService}）零改动——
 * 这正是端口-适配器（六边形）架构的价值。
 */
public interface PaymentGateway {

    /** 发起支付，返回渠道流水号（本地模拟始终成功） */
    PaymentResult pay(String paymentNo, Money amount);

    /** 发起退款，返回渠道流水号（本地模拟始终成功） */
    PaymentResult refund(String paymentNo, Money amount);
}
