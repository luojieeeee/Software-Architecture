package com.jianai.member.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 储值流水持久化对象（t_mbr_balance_log，只增不改 —— 无 version / deleted）。
 *
 * <p>审计事实表刻意不做逻辑删除：流水的全部价值就在于「不可消失」。
 */
@TableName("t_mbr_balance_log")
public class BalanceLogPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long memberId;

    /** 类型码：1 充值 / 2 充值赠送 / 3 消费 / 4 退费 */
    private Integer bizType;

    /** 发生金额（元） */
    private BigDecimal amount;

    /** 本笔后余额快照（元） */
    private BigDecimal balanceAfter;

    /** 业务单号：充值单号 / 预约单号 / 退费单号 */
    private String bizNo;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Integer getBizType() {
        return bizType;
    }

    public void setBizType(Integer bizType) {
        this.bizType = bizType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public void setBalanceAfter(BigDecimal balanceAfter) {
        this.balanceAfter = balanceAfter;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
