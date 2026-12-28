package com.jianai.member.application;

import com.jianai.common.domain.Money;
import com.jianai.member.domain.BalanceLog;
import com.jianai.member.domain.BalanceLogType;
import com.jianai.member.domain.Member;
import com.jianai.member.domain.MemberLevel;
import com.jianai.member.domain.MemberStatus;
import com.jianai.member.domain.PointLog;
import com.jianai.member.domain.PointLogType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Member 聚合根单测：不变式（余额非负、流水必备、冻结禁资金、退费不穿底、
 * 等级只升不降）全部在此验证——这些规则若散落到 Service 层，
 * 单测就只能通过 HTTP 覆盖，成本高一个量级。
 */
class MemberTest {

    // ==================== 建档 ====================

    @Nested
    @DisplayName("建档")
    class Create {

        @Test
        @DisplayName("手机号脱敏 + 哈希；初始资金为零")
        void createMasksPhoneAndStartsEmpty() {
            Member member = Member.create("M20261024-0001", "13800000004");

            assertEquals("138****0004", member.getPhoneMasked());
            assertEquals(64, member.getPhoneHash().length());
            assertNotEquals("13800000004", member.getPhoneMasked(),
                    "不明文存储手机号（合规 §1.5）");
            assertEquals(Money.zero(), member.getAccount().getBalance());
            assertEquals(0, member.getAccount().getPoints());
            assertEquals(Money.zero(), member.getAccount().getTotalSpend());
            assertEquals(MemberLevel.NORMAL, member.getAccount().getLevel());
            assertEquals(MemberStatus.ACTIVE, member.getAccount().getStatus());
            assertEquals(0, member.getAccount().getVersion());
        }

        @Test
        @DisplayName("同一手机号哈希稳定（检索/查重依赖）")
        void hashIsStable() {
            assertEquals(Member.create("M1", "13800000004").getPhoneHash(),
                    Member.create("M2", "13800000004").getPhoneHash());
        }

        @Test
        @DisplayName("非法手机号（非 11 位 / 非数字）拒绝建档")
        void rejectsIllegalPhone() {
            assertThrows(IllegalArgumentException.class,
                    () -> Member.create("M1", "1380000004"));
            assertThrows(IllegalArgumentException.class,
                    () -> Member.create("M1", "1380000004a"));
            assertThrows(IllegalArgumentException.class,
                    () -> Member.create("M1", null));
        }
    }

    // ==================== 充值（FR-11） ====================

    @Nested
    @DisplayName("充值")
    class Recharge {

        @Test
        @DisplayName("充 500 送 30：两笔流水，余额快照正确")
        void rechargeWithGift() {
            Member member = Member.create("M1", "13800000004");

            List<BalanceLog> logs = MemberAccountRules.recharge(member.getAccount(), Money.of(500), "RC20261024-001");

            assertEquals(Money.of(530), member.getAccount().getBalance());
            assertEquals(2, logs.size());

            BalanceLog paid = logs.get(0);
            assertEquals(BalanceLogType.RECHARGE, paid.getBizType());
            assertEquals(Money.of(500), paid.getAmount());
            assertEquals(Money.of(500), paid.getBalanceAfter());

            BalanceLog gift = logs.get(1);
            assertEquals(BalanceLogType.GIFT, gift.getBizType());
            assertEquals(Money.of(30), gift.getAmount());
            assertEquals(Money.of(530), gift.getBalanceAfter());
        }

        @Test
        @DisplayName("档位边界：499.99 无赠送 / 500 送 30 / 1000 送 80 / 2000 送 200")
        void giftTiers() {
            assertEquals(Money.zero(), MemberAccountRules.giftFor(Money.of("499.99")));
            assertEquals(Money.of(30), MemberAccountRules.giftFor(Money.of(500)));
            assertEquals(Money.of(80), MemberAccountRules.giftFor(Money.of(1000)));
            assertEquals(Money.of(200), MemberAccountRules.giftFor(Money.of(2000)));
        }

        @Test
        @DisplayName("充 300（低于档位）无赠送，仅一笔流水")
        void rechargeWithoutGift() {
            Member member = Member.create("M1", "13800000004");

            List<BalanceLog> logs = MemberAccountRules.recharge(member.getAccount(), Money.of(300), "RC-001");

            assertEquals(Money.of(300), member.getAccount().getBalance());
            assertEquals(1, logs.size());
        }

        @Test
        @DisplayName("零金额 / 空单号拒绝")
        void rejectsInvalidArgs() {
            Member member = Member.create("M1", "13800000004");
            assertThrows(IllegalArgumentException.class,
                    () -> MemberAccountRules.recharge(member.getAccount(), Money.zero(), "RC-001"));
            assertThrows(IllegalArgumentException.class,
                    () -> MemberAccountRules.recharge(member.getAccount(), Money.of(100), "  "));
        }
    }

    // ==================== 消费（R-3 内存侧） ====================

    @Nested
    @DisplayName("消费")
    class Consume {

        /**
         * 构造「余额恰好为 X」的会员。
         *
         * <p>用 {@link Member#restore} 而非 {@code create + recharge}：充值会触发
         * 档位赠送（≥1000 送 80），使实际余额 ≠ 传入值，污染后续断言语义。
         * 赠送规则本身由 {@link Recharge#appliesTierGift} 单独覆盖。
         */
        private Member memberWithBalance(String balance) {
            return Member.restore(1L, "M1", "138****0004", "hash",
                    MemberLevel.NORMAL, Money.of(balance), 0, Money.zero(),
                    MemberStatus.ACTIVE, 0, null, null);
        }

        @Test
        @DisplayName("扣减 + 累计消费 + 1 元 1 分赠积分 + 两笔流水")
        void consumeEarnsPoints() {
            Member member = memberWithBalance("1000");

            MemberAccountRules.Consumption change = MemberAccountRules.consume(member.getAccount(), Money.of("68.00"), "AP20261024-001");

            assertEquals(Money.of(932), member.getAccount().getBalance());
            assertEquals(Money.of(68), member.getAccount().getTotalSpend());
            assertEquals(68, member.getAccount().getPoints());

            List<BalanceLog> balanceLogs = change.balanceLogs();
            assertEquals(1, balanceLogs.size());
            assertEquals(BalanceLogType.CONSUME, balanceLogs.get(0).getBizType());
            assertEquals(Money.of(932), balanceLogs.get(0).getBalanceAfter());
            assertEquals("AP20261024-001", balanceLogs.get(0).getBizNo());

            List<PointLog> pointLogs = change.pointLogs();
            assertEquals(1, pointLogs.size());
            assertEquals(PointLogType.EARN, pointLogs.get(0).getBizType());
            assertEquals(68, pointLogs.get(0).getPoints());
            assertEquals(68, pointLogs.get(0).getPointsAfter());
        }

        @Test
        @DisplayName("余额不足拒绝（不透支）")
        void rejectsOverdraft() {
            Member member = memberWithBalance("50");

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.consume(member.getAccount(), Money.of("50.01"), "AP-001"));
            assertTrue(ex.getMessage().contains("余额不足"));
            assertEquals(Money.of(50), member.getAccount().getBalance(), "失败不得改动余额");
            assertEquals(Money.zero(), member.getAccount().getTotalSpend());
        }

        @Test
        @DisplayName("恰好扣光（边界）：余额归零合法")
        void consumeExactBalance() {
            Member member = memberWithBalance("68");

            MemberAccountRules.consume(member.getAccount(), Money.of(68), "AP-001");

            assertTrue(member.getAccount().getBalance().isZero());
        }

        @Test
        @DisplayName("累计消费跨阈值触发升级：1000 → 银卡")
        void levelUpgradeOnSpend() {
            Member member = memberWithBalance("2000");

            MemberAccountRules.consume(member.getAccount(), Money.of(1000), "AP-001");

            assertEquals(MemberLevel.SILVER, member.getAccount().getLevel());
        }

        @Test
        @DisplayName("等级只升不降：金卡会员消费小额不降级")
        void levelNeverDemotes() {
            Member member = Member.restore(1L, "M1", "138****0004", "hash",
                    MemberLevel.GOLD, Money.of(2000), 0, Money.of(6000),
                    MemberStatus.ACTIVE, 0, null, null);

            MemberAccountRules.consume(member.getAccount(), Money.of(100), "AP-001");

            assertEquals(MemberLevel.GOLD, member.getAccount().getLevel());
        }
    }

    // ==================== 退费 ====================

    @Nested
    @DisplayName("退费")
    class Refund {

        @Test
        @DisplayName("余额加回 + 累计消费回退 + REFUND 流水")
        void refundsToBalance() {
            // 充 1000 触发档位赠送 80 → 1080；消费 300 → 780
            Member member = Member.create("M1", "13800000004");
            MemberAccountRules.recharge(member.getAccount(), Money.of(1000), "RC-001");
            MemberAccountRules.consume(member.getAccount(), Money.of(300), "AP-001");

            List<BalanceLog> logs = MemberAccountRules.refund(member.getAccount(), Money.of(300), "RF-001");

            // 退回的是实付本金，赠款不退（营销成本已发生）→ 780 + 300 = 1080
            assertEquals(Money.of(1080), member.getAccount().getBalance());
            assertEquals(Money.zero(), member.getAccount().getTotalSpend());
            assertEquals(1, logs.size());
            assertEquals(BalanceLogType.REFUND, logs.get(0).getBizType());
            assertEquals(Money.of(1080), logs.get(0).getBalanceAfter());
        }

        @Test
        @DisplayName("充 1000 送 80：赠款记 GIFT 流水且可消费（03-逻辑架构视图 §3.5.3）")
        void appliesTierGift() {
            Member member = Member.create("M1", "13800000004");

            List<BalanceLog> logs = MemberAccountRules.recharge(member.getAccount(), Money.of(1000), "RC-001");

            assertEquals(Money.of(1080), member.getAccount().getBalance(), "本金 1000 + 赠送 80");
            assertEquals(2, logs.size(), "RECHARGE + GIFT 两笔流水");
            assertEquals(BalanceLogType.RECHARGE, logs.get(0).getBizType());
            assertEquals(Money.of(1000), logs.get(0).getBalanceAfter());
            assertEquals(BalanceLogType.GIFT, logs.get(1).getBizType());
            assertEquals(Money.of(80), logs.get(1).getAmount());
            assertEquals(Money.zero(), member.getAccount().getTotalSpend(), "赠款不计入累计消费");
        }

        @Test
        @DisplayName("退费超出累计消费拒绝（防穿底）")
        void rejectsRefundBeyondSpend() {
            Member member = Member.create("M1", "13800000004");
            MemberAccountRules.recharge(member.getAccount(), Money.of(1000), "RC-001");
            MemberAccountRules.consume(member.getAccount(), Money.of(100), "AP-001");

            assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.refund(member.getAccount(), Money.of(101), "RF-001"));
        }
    }

    // ==================== 积分（FR-12） ====================

    @Nested
    @DisplayName("积分")
    class Points {

        @Test
        @DisplayName("扣减正常 + 流水；不足拒绝")
        void deductPoints() {
            Member member = Member.create("M1", "13800000004");
            MemberAccountRules.recharge(member.getAccount(), Money.of(1000), "RC-001");
            MemberAccountRules.consume(member.getAccount(), Money.of(200), "AP-001"); // +200 分

            List<PointLog> logs = MemberAccountRules.deductPoints(member.getAccount(), 150, "兑换洗发水");

            assertEquals(50, member.getAccount().getPoints());
            assertEquals(1, logs.size());
            assertEquals(PointLogType.DEDUCT, logs.get(0).getBizType());
            assertEquals(150, logs.get(0).getPoints());
            assertEquals(50, logs.get(0).getPointsAfter());
            assertEquals("兑换洗发水", logs.get(0).getBizNo());

            assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.deductPoints(member.getAccount(), 51, "超扣"));
        }

        @Test
        @DisplayName("零/负积分拒绝")
        void rejectsNonPositive() {
            Member member = Member.create("M1", "13800000004");
            assertThrows(IllegalArgumentException.class,
                    () -> MemberAccountRules.deductPoints(member.getAccount(), 0, "x"));
            assertThrows(IllegalArgumentException.class,
                    () -> MemberAccountRules.deductPoints(member.getAccount(), -5, "x"));
        }
    }

    // ==================== 冻结 ====================

    @Nested
    @DisplayName("冻结")
    class Freeze {

        @Test
        @DisplayName("冻结后一切资金操作拒绝，查询属性仍可读")
        void frozenBlocksMoneyOps() {
            Member member = Member.create("M1", "13800000004");
            MemberAccountRules.recharge(member.getAccount(), Money.of(500), "RC-001");
            member.getAccount().setStatus(MemberStatus.FROZEN);

            assertFalse(member.getAccount().getStatus().isActive());
            assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.recharge(member.getAccount(), Money.of(100), "RC-002"));
            assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.consume(member.getAccount(), Money.of(10), "AP-001"));
            assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.refund(member.getAccount(), Money.of(10), "RF-001"));
            assertThrows(IllegalStateException.class,
                    () -> MemberAccountRules.deductPoints(member.getAccount(), 1, "x"));
            // 查询不受影响
            assertEquals(Money.of(530), member.getAccount().getBalance());
        }

        @Test
        @DisplayName("解冻后恢复")
        void unfreezeRestores() {
            Member member = Member.create("M1", "13800000004");
            member.getAccount().setStatus(MemberStatus.FROZEN);
            member.getAccount().setStatus(MemberStatus.ACTIVE);

            assertTrue(member.getAccount().getStatus().isActive());
            MemberAccountRules.recharge(member.getAccount(), Money.of(100), "RC-001");
            assertEquals(Money.of(100), member.getAccount().getBalance());
        }
    }

}
