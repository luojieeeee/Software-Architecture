package com.jianai.member.domain;

import com.jianai.common.domain.Money;

import java.time.LocalDateTime;

/** 会员储值账户单笔变动及变动后的余额快照。 */
public class BalanceLog {

    private Long id;

    private Long memberId;

    private BalanceLogType bizType;

    /** 发生金额（正数；方向由 bizType 表达） */
    private Money amount;

    /** 本笔变动后的余额快照 */
    private Money balanceAfter;

    /** 业务单号：充值单号 / 预约单号 / 退费单号，用于对账与幂等排查 */
    private String bizNo;

    private LocalDateTime createdAt;

    private BalanceLog() {
    }

    /** 由账户规则或结算用例创建流水数据。 */
    public static BalanceLog record(Long memberId, BalanceLogType bizType, Money amount,
                             Money balanceAfter, String bizNo) {
        BalanceLog log = new BalanceLog();
        log.memberId = memberId;
        log.bizType = bizType;
        log.amount = amount;
        log.balanceAfter = balanceAfter;
        log.bizNo = bizNo;
        return log;
    }

    /** 从持久化状态还原（供基础设施层装配） */
    public static BalanceLog restore(Long id, Long memberId, BalanceLogType bizType,
                                     Money amount, Money balanceAfter, String bizNo,
                                     LocalDateTime createdAt) {
        BalanceLog log = new BalanceLog();
        log.id = id;
        log.memberId = memberId;
        log.bizType = bizType;
        log.amount = amount;
        log.balanceAfter = balanceAfter;
        log.bizNo = bizNo;
        log.createdAt = createdAt;
        return log;
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public BalanceLogType getBizType() {
        return bizType;
    }

    public Money getAmount() {
        return amount;
    }

    public Money getBalanceAfter() {
        return balanceAfter;
    }

    public String getBizNo() {
        return bizNo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void assignId(Long id) {
        this.id = id;
    }
}
