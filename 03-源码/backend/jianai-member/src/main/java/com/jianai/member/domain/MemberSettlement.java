package com.jianai.member.domain;

import java.math.BigDecimal;

/** 预约模块在同一本地事务内调用会员结算，身份及金额规则由服务端执行。 */
public interface MemberSettlement {
    BigDecimal discountRate(Long memberId);
    boolean isSuperMember(Long memberId);
    void settle(Long memberId, String paymentNo, String appointmentNo, Long storeId,
                String serviceName, int payType, BigDecimal amount);
    void refund(String paymentNo);
}
