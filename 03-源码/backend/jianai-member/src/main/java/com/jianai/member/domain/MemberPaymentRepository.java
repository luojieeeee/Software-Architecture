package com.jianai.member.domain;

import java.math.BigDecimal;
import java.util.List;

/** 办卡及订单结算持久化入口，所有资金写入前先锁定会员账户。 */
public interface MemberPaymentRepository {
    void lockAccount(Long memberId);
    MemberCard findCard(Long memberId);
    void openCard(Long memberId, String sourceBizNo);
    BigDecimal findRecharge(Long memberId, String bizNo);
    void recordRecharge(Long memberId, String bizNo, BigDecimal amount);
    MemberConsumption findConsumption(String paymentNo);
    void insertConsumption(MemberConsumption consumption);
    void markRefunded(String paymentNo);
    List<MemberConsumption> findConsumptions(Long memberId);
    int settleAccount(Long memberId, BigDecimal amount, BigDecimal balanceDebit, int points, int level);
    int refundAccount(Long memberId, BigDecimal amount, BigDecimal balanceCredit, int points);
}
