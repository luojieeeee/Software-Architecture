package com.jianai.appointment.application;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 支付单号生成器（模式与 {@link AppointmentNoGenerator} 一致）。
 *
 * <p>格式：{@code PAY + yyyyMMddHHmmss + 4位随机数}，如
 * {@code PAY202610241430075123}。带时间前缀便于客服凭单号排查，
 * 4 位随机数应对单秒并发，数据库 {@code uk_payment_no} 唯一索引兜底。
 */
@Component
public class PaymentNoGenerator {

    private static final String PREFIX = "PAY";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public String generate() {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        int random = ThreadLocalRandom.current().nextInt(10000);
        return PREFIX + timestamp + String.format("%04d", random);
    }
}
