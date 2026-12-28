package com.jianai.common.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 金额值对象测试（R6 架构门禁的验证）。
 */
class MoneyTest {

    @Test
    @DisplayName("金额运算无浮点误差")
    void shouldAvoidFloatingPointError() {
        // 若用 double: 0.1 + 0.2 = 0.30000000000000004
        Money a = Money.of("0.1");
        Money b = Money.of("0.2");
        assertEquals(Money.of("0.3"), a.plus(b));
    }

    @Test
    @DisplayName("统一保留 2 位小数：19.9 与 19.90 相等")
    void shouldNormalizeScale() {
        assertEquals(Money.of("19.90"), Money.of("19.9"));
        assertEquals("19.90", Money.of("19.9").toPlainString());
    }

    @Test
    @DisplayName("拒绝负金额")
    void shouldRejectNegative() {
        assertThrows(IllegalArgumentException.class, () -> new Money(BigDecimal.valueOf(-1)));
    }

    @Test
    @DisplayName("拒绝 null")
    void shouldRejectNull() {
        assertThrows(NullPointerException.class, () -> new Money(null));
    }

    @Test
    @DisplayName("减法结果为负时抛异常（不透支）")
    void shouldRejectOverdraft() {
        Money balance = Money.of("50.00");
        Money price = Money.of("68.00");
        assertThrows(IllegalArgumentException.class, () -> balance.minus(price));
    }

    @Test
    @DisplayName("余额充足性判断")
    void shouldCompareAmounts() {
        Money balance = Money.of("100.00");
        assertTrue(balance.isGreaterThanOrEqual(Money.of("100.00")));
        assertTrue(balance.isGreaterThanOrEqual(Money.of("50.00")));
        assertFalse(balance.isGreaterThanOrEqual(Money.of("100.01")));
    }

    @Test
    @DisplayName("零元判断与构造")
    void shouldHandleZero() {
        assertTrue(Money.zero().isZero());
        assertFalse(Money.of("0.01").isZero());
        assertTrue(Money.of(0).isZero());
    }

    @Test
    @DisplayName("加法不修改原对象（值对象不可变）")
    void shouldBeImmutable() {
        Money a = Money.of("10.00");
        Money b = Money.of("5.00");
        Money sum = a.plus(b);
        assertEquals(Money.of("10.00"), a, "原对象不应被修改");
        assertEquals(Money.of("15.00"), sum);
    }
}
