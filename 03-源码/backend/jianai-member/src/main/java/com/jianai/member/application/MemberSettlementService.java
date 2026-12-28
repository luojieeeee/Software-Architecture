package com.jianai.member.application;

import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.member.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MemberSettlementService implements MemberSettlement {
    private static final BigDecimal SUPER_DISCOUNT = new BigDecimal("0.88");
    private final MemberRepository members;
    private final MemberPaymentRepository payments;

    @Override
    @Transactional(readOnly = true)
    public boolean isSuperMember(Long memberId) {
        findMember(memberId);
        return payments.findCard(memberId) != null;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal discountRate(Long memberId) {
        Member member = findMember(memberId);
        if (!member.getAccount().getStatus().isActive()) throw new BizException(ErrorCode.MEMBER_FROZEN);
        return payments.findCard(memberId) == null ? BigDecimal.ONE : SUPER_DISCOUNT;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void settle(Long memberId, String paymentNo, String appointmentNo, Long storeId,
                       String serviceName, int payType, BigDecimal amount) {
        if (memberId != null) payments.lockAccount(memberId);
        MemberConsumption existing = payments.findConsumption(paymentNo);
        if (existing != null) {
            if (!Objects.equals(existing.getMemberId(), memberId) || existing.getAmount().compareTo(amount) != 0
                    || existing.getPayType() != payType || Boolean.TRUE.equals(existing.getRefunded())) {
                throw new BizException(ErrorCode.CONFLICT, "该支付单已结算，请刷新查看");
            }
            return;
        }
        if (memberId == null) {
            if (payType != 3 || amount.signum() <= 0) throw new BizException(ErrorCode.BAD_REQUEST, "未关联会员的现场订单仅支持到店收款");
            MemberConsumption voucher = new MemberConsumption();
            voucher.setPaymentNo(paymentNo);
            voucher.setAppointmentNo(appointmentNo);
            voucher.setStoreId(storeId);
            voucher.setServiceName(serviceName);
            voucher.setPayType(payType);
            voucher.setAmount(amount);
            voucher.setEarnedPoints(0);
            voucher.setAccountSettled(false);
            payments.insertConsumption(voucher);
            return;
        }
        Member member = findMember(memberId);
        if (!member.getAccount().getStatus().isActive()) throw new BizException(ErrorCode.MEMBER_FROZEN);
        BigDecimal debit = payType == 1 ? amount : BigDecimal.ZERO;
        if (payType == 1 && payments.findCard(memberId) == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "储值办卡后可使用余额支付");
        }
        if (amount.signum() <= 0) throw new BizException(ErrorCode.BAD_REQUEST, "应付金额须大于零");
        if (member.getAccount().getBalance().amount().compareTo(debit) < 0) {
            throw new BizException(ErrorCode.MEMBER_BALANCE_NOT_ENOUGH);
        }
        int points = amount.intValue();
        int level = MemberLevel.forTotalSpend(member.getAccount().getTotalSpend().plus(new Money(amount))).getCode();
        if (payments.settleAccount(memberId, amount, debit, points, level) != 1) {
            throw new BizException(ErrorCode.CONFLICT, "账户状态已更新，请刷新后重试");
        }
        if (debit.signum() > 0) {
            members.insertBalanceLogs(List.of(BalanceLog.record(memberId, BalanceLogType.CONSUME, new Money(debit),
                    member.getAccount().getBalance().minus(new Money(debit)), paymentNo)));
        }
        if (points > 0) {
            members.insertPointLogs(List.of(PointLog.record(memberId, PointLogType.EARN, points,
                    member.getAccount().getPoints() + points, paymentNo)));
        }
        MemberConsumption consumption = new MemberConsumption();
        consumption.setMemberId(memberId);
        consumption.setPaymentNo(paymentNo);
        consumption.setAppointmentNo(appointmentNo);
        consumption.setStoreId(storeId);
        consumption.setServiceName(serviceName);
        consumption.setPayType(payType);
        consumption.setAmount(amount);
        consumption.setEarnedPoints(points);
        consumption.setAccountSettled(true);
        payments.insertConsumption(consumption);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void refund(String paymentNo) {
        MemberConsumption consumption = payments.findConsumption(paymentNo);
        if (consumption == null) throw new BizException(ErrorCode.CONFLICT, "该历史支付缺少消费凭证，请先核对账务");
        Long id = consumption.getMemberId();
        if (id != null) payments.lockAccount(id);
        consumption = payments.findConsumption(paymentNo);
        if (Boolean.TRUE.equals(consumption.getRefunded())) return;
        if (Boolean.FALSE.equals(consumption.getAccountSettled())) {
            payments.markRefunded(paymentNo);
            return;
        }
        Member member = findMember(id);
        BigDecimal amount = consumption.getAmount();
        BigDecimal credit = consumption.getPayType() == 1 ? amount : BigDecimal.ZERO;
        int points = Math.min(member.getAccount().getPoints(), consumption.getEarnedPoints());
        if (payments.refundAccount(id, amount, credit, points) != 1) {
            throw new BizException(ErrorCode.CONFLICT, "退款账户已更新，请重试");
        }
        if (credit.signum() > 0) {
            members.insertBalanceLogs(List.of(BalanceLog.record(id, BalanceLogType.REFUND, new Money(credit),
                    member.getAccount().getBalance().plus(new Money(credit)), paymentNo)));
        }
        if (points > 0) {
            members.insertPointLogs(List.of(PointLog.record(id, PointLogType.DEDUCT, points,
                    member.getAccount().getPoints() - points, paymentNo + "-REFUND")));
        }
        payments.markRefunded(paymentNo);
    }

    private Member findMember(Long id) {
        return members.findById(id).orElseThrow(() -> new BizException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
