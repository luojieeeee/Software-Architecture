package com.jianai.member.domain;

import com.jianai.common.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 会员等级规则单测（FR-10）：阈值升级 + 只升不降 + 脏码兜底。
 */
class MemberLevelTest {

    @Test
    @DisplayName("累计消费阈值：0/999.99→NORMAL，1000→SILVER，5000→GOLD，20000→DIAMOND")
    void thresholds() {
        assertEquals(MemberLevel.NORMAL, MemberLevel.forTotalSpend(Money.zero()));
        assertEquals(MemberLevel.NORMAL, MemberLevel.forTotalSpend(Money.of("999.99")));
        assertEquals(MemberLevel.SILVER, MemberLevel.forTotalSpend(Money.of(1000)));
        assertEquals(MemberLevel.SILVER, MemberLevel.forTotalSpend(Money.of("4999.99")));
        assertEquals(MemberLevel.GOLD, MemberLevel.forTotalSpend(Money.of(5000)));
        assertEquals(MemberLevel.GOLD, MemberLevel.forTotalSpend(Money.of("19999.99")));
        assertEquals(MemberLevel.DIAMOND, MemberLevel.forTotalSpend(Money.of(20000)));
    }

    @Test
    @DisplayName("null 累计消费兜底 NORMAL")
    void nullSafe() {
        assertEquals(MemberLevel.NORMAL, MemberLevel.forTotalSpend(null));
    }

    @Test
    @DisplayName("只升不降：upgradeTo 取较高者")
    void monotonicUpgrade() {
        assertEquals(MemberLevel.SILVER, MemberLevel.NORMAL.upgradeTo(MemberLevel.SILVER));
        assertEquals(MemberLevel.GOLD, MemberLevel.GOLD.upgradeTo(MemberLevel.SILVER));
        assertEquals(MemberLevel.DIAMOND,
                MemberLevel.DIAMOND.upgradeTo(MemberLevel.NORMAL));
        assertEquals(MemberLevel.NORMAL, MemberLevel.NORMAL.upgradeTo(null));
    }

    @Test
    @DisplayName("折扣率：普通无折扣，钻石 85 折")
    void discountRates() {
        assertEquals(0, MemberLevel.NORMAL.getDiscountRate().compareTo(Money.of("1.00").amount()));
        assertEquals(0, MemberLevel.SILVER.getDiscountRate().compareTo(Money.of("0.95").amount()));
        assertEquals(0, MemberLevel.GOLD.getDiscountRate().compareTo(Money.of("0.90").amount()));
        assertEquals(0, MemberLevel.DIAMOND.getDiscountRate().compareTo(Money.of("0.85").amount()));
    }

    @Test
    @DisplayName("数据库码值解析：未知码兜底 NORMAL")
    void fromCode() {
        assertEquals(MemberLevel.NORMAL, MemberLevel.fromCode(0));
        assertEquals(MemberLevel.DIAMOND, MemberLevel.fromCode(3));
        assertEquals(MemberLevel.NORMAL, MemberLevel.fromCode(99));
        assertEquals(MemberLevel.NORMAL, MemberLevel.fromCode(null));
    }

    @Test
    @DisplayName("MemberStatus 未知码按冻结处理（fail-safe）")
    void statusFailSafe() {
        assertEquals(MemberStatus.ACTIVE, MemberStatus.fromCode(1));
        assertEquals(MemberStatus.FROZEN, MemberStatus.fromCode(0));
        assertEquals(MemberStatus.FROZEN, MemberStatus.fromCode(42));
        assertEquals(MemberStatus.FROZEN, MemberStatus.fromCode(null));
    }
}
