package com.jianai.member.dto;

import com.jianai.member.domain.BalanceLog;

/**
 * 储值流水响应（对账视图：每一笔钱从哪里来、到哪去、之后余额多少）。
 */
public class BalanceLogResponse {

    private Long id;

    /** 类型码：1 充值 / 2 充值赠送 / 3 消费 / 4 退费 */
    private int bizType;

    private String bizTypeLabel;

    /** 发生金额（元） */
    private String amount;

    /** 本笔后余额快照（元） */
    private String balanceAfter;

    /** 业务单号 */
    private String bizNo;

    private String createdAt;

    public static BalanceLogResponse from(BalanceLog log) {
        BalanceLogResponse r = new BalanceLogResponse();
        r.id = log.getId();
        r.bizType = log.getBizType().getCode();
        r.bizTypeLabel = log.getBizType().getLabel();
        r.amount = log.getAmount().toPlainString();
        r.balanceAfter = log.getBalanceAfter().toPlainString();
        r.bizNo = log.getBizNo();
        r.createdAt = log.getCreatedAt() == null ? null : log.getCreatedAt().toString();
        return r;
    }

    public Long getId() {
        return id;
    }

    public int getBizType() {
        return bizType;
    }

    public String getBizTypeLabel() {
        return bizTypeLabel;
    }

    public String getAmount() {
        return amount;
    }

    public String getBalanceAfter() {
        return balanceAfter;
    }

    public String getBizNo() {
        return bizNo;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
