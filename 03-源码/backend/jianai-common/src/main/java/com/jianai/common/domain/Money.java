package com.jianai.common.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 金额值对象（公共领域类型）。
 *
 * <p><b>为什么放在 common 而非某个业务模块：</b>
 * 最初放在 appointment 模块，结果 service 模块的 {@code ServiceItem.price}
 * 也要用它，形成 appointment ⇄ service 循环依赖，Maven 直接报错。
 * 金额是**通用领域概念**，本就不该归属任何单一业务模块。
 * 这是「发现循环依赖 → 提取共享概念到 common」的典型案例。
 *
 * <p><b>为什么不用 double/float（R6 架构门禁强制）：</b>
 * {@code 0.1 + 0.2 = 0.30000000000000004}。储值、退款这类场景
 * 一丁点误差都是事故。BigDecimal 是唯一可靠选择。
 *
 * @param amount 金额，单位元
 */
public record Money(BigDecimal amount) {

    public Money {
        Objects.requireNonNull(amount, "金额不能为 null");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("金额不能为负数: " + amount);
        }
        // 统一保留 2 位小数，避免 19.9 与 19.90 被当成不同值
        amount = amount.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /** 从字符串构造，如 Money.of("19.90") */
    public static Money of(String value) {
        return new Money(new BigDecimal(value));
    }

    /** 从整数元构造 */
    public static Money of(int yuan) {
        return new Money(BigDecimal.valueOf(yuan));
    }

    /** 零元 */
    public static Money zero() {
        return new Money(BigDecimal.ZERO);
    }

    /** 加法 */
    public Money plus(Money other) {
        return new Money(this.amount.add(other.amount));
    }

    /** 减法，结果为负时抛异常（不允许透支） */
    public Money minus(Money other) {
        return new Money(this.amount.subtract(other.amount));
    }

    /** 是否大于等于另一金额（用于余额充足性判断） */
    public boolean isGreaterThanOrEqual(Money other) {
        return this.amount.compareTo(other.amount) >= 0;
    }

    /** 是否为零 */
    public boolean isZero() {
        return this.amount.signum() == 0;
    }

    /** 转为字符串，固定 2 位小数 */
    public String toPlainString() {
        return amount.toPlainString();
    }
}
