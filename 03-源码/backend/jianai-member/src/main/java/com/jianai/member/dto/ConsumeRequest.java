package com.jianai.member.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

/**
 * 储值消费扣减请求（预约支付等场景的前置能力，R-3 并发验证的入口）。
 */
public class ConsumeRequest {

    /** 扣减金额（元），必须 > 0 */
    @DecimalMin(value = "0.01", message = "消费金额必须大于 0")
    private BigDecimal amount;

    /** 业务单号（预约单号 / 消费单号） */
    @NotBlank(message = "业务单号不能为空")
    private String bizNo;

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }
}
