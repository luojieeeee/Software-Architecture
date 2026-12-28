package com.jianai.appointment.infrastructure.payment;

import com.jianai.appointment.domain.payment.PaymentGateway;
import com.jianai.appointment.domain.payment.PaymentResult;
import com.jianai.common.domain.Money;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 本地模拟支付网关（ADR-010 默认实现）。
 *
 * <p>不接入任何真实支付渠道。{@code pay/refund} 立即返回成功，并生成一个
 * 以 {@code MOCK} 为前缀的模拟渠道流水号，便于日志追踪。
 *
 * <p><b>替换真实渠道：</b>实现 {@link PaymentGateway} 的另一个 Bean（如
 * {@code WechatPaymentGateway}），在 Spring 配置中将其设为优先注入即可，
 * 业务层无需任何改动。
 */
@Component
public class MockPaymentGateway implements PaymentGateway {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    @Override
    public PaymentResult pay(String paymentNo, Money amount) {
        String channelNo = "MOCK" + LocalDateTime.now().format(FORMATTER);
        return new PaymentResult(true, channelNo);
    }

    @Override
    public PaymentResult refund(String paymentNo, Money amount) {
        String channelNo = "MOCK-R" + LocalDateTime.now().format(FORMATTER);
        return new PaymentResult(true, channelNo);
    }
}
