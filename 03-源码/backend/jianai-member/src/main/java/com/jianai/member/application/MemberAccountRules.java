package com.jianai.member.application;

import com.jianai.common.domain.Money;
import com.jianai.member.domain.BalanceLog;
import com.jianai.member.domain.BalanceLogType;
import com.jianai.member.domain.MemberAccount;
import com.jianai.member.domain.MemberLevel;
import com.jianai.member.domain.PointLog;
import com.jianai.member.domain.PointLogType;

import java.util.List;

public final class MemberAccountRules {
    private MemberAccountRules() {
    }

    public static List<BalanceLog> recharge(MemberAccount account, Money amount, String bizNo) {
        requireActive(account);
        requirePositive(amount);
        String reference = requireReference(bizNo);
        Money balanceAfterPayment = account.getBalance().plus(amount);
        BalanceLog payment = BalanceLog.record(account.getMemberId(), BalanceLogType.RECHARGE, amount,
                balanceAfterPayment, reference);
        Money gift = giftFor(amount);
        account.setBalance(balanceAfterPayment.plus(gift));
        if (gift.isZero()) return List.of(payment);
        return List.of(payment, BalanceLog.record(account.getMemberId(), BalanceLogType.GIFT, gift,
                account.getBalance(), reference + ":GIFT"));
    }

    public static Consumption consume(MemberAccount account, Money amount, String bizNo) {
        requireActive(account);
        requirePositive(amount);
        String reference = requireReference(bizNo);
        if (!account.getBalance().isGreaterThanOrEqual(amount)) {
            throw new IllegalStateException("储值余额不足");
        }
        int earned = amount.amount().intValue();
        int points = Math.addExact(account.getPoints(), earned);
        account.setBalance(account.getBalance().minus(amount));
        account.setTotalSpend(account.getTotalSpend().plus(amount));
        account.setLevel(account.getLevel().upgradeTo(MemberLevel.forTotalSpend(account.getTotalSpend())));
        account.setPoints(points);
        BalanceLog debit = BalanceLog.record(account.getMemberId(), BalanceLogType.CONSUME, amount,
                account.getBalance(), reference);
        List<PointLog> pointsEarned = earned > 0
                ? List.of(PointLog.record(account.getMemberId(), PointLogType.EARN, earned, points, reference))
                : List.of();
        return new Consumption(List.of(debit), pointsEarned);
    }

    public static List<BalanceLog> refund(MemberAccount account, Money amount, String bizNo) {
        requireActive(account);
        requirePositive(amount);
        String reference = requireReference(bizNo);
        if (!account.getTotalSpend().isGreaterThanOrEqual(amount)) {
            throw new IllegalStateException("退费金额超出累计消费");
        }
        account.setBalance(account.getBalance().plus(amount));
        account.setTotalSpend(account.getTotalSpend().minus(amount));
        return List.of(BalanceLog.record(account.getMemberId(), BalanceLogType.REFUND,
                amount, account.getBalance(), reference));
    }

    public static List<PointLog> deductPoints(MemberAccount account, int points, String bizNo) {
        requireActive(account);
        if (points <= 0) throw new IllegalArgumentException("扣减积分必须为正数");
        String reference = requireReference(bizNo);
        if (account.getPoints() < points) throw new IllegalStateException("积分不足");
        account.setPoints(account.getPoints() - points);
        return List.of(PointLog.record(account.getMemberId(), PointLogType.DEDUCT, points, account.getPoints(), reference));
    }

    public static Money giftFor(Money amount) {
        if (amount == null) return Money.zero();
        if (amount.isGreaterThanOrEqual(Money.of(2000))) return Money.of(200);
        if (amount.isGreaterThanOrEqual(Money.of(1000))) return Money.of(80);
        if (amount.isGreaterThanOrEqual(Money.of(500))) return Money.of(30);
        return Money.zero();
    }

    private static void requireActive(MemberAccount account) {
        if (!account.getStatus().isActive()) throw new IllegalStateException("会员账号已冻结，暂不支持资金操作");
    }

    private static void requirePositive(Money amount) {
        if (amount == null || amount.isZero()) throw new IllegalArgumentException("金额必须大于 0");
    }

    private static String requireReference(String bizNo) {
        if (bizNo == null || bizNo.isBlank()) throw new IllegalArgumentException("业务单号不能为空");
        return bizNo.trim();
    }

    public record Consumption(List<BalanceLog> balanceLogs, List<PointLog> pointLogs) { }
}
