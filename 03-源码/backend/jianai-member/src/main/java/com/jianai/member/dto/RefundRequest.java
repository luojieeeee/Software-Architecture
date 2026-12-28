package com.jianai.member.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

/**
 * 退费请求（取消预约 / 爽约申诉退回储值）。
 */
public class RefundRequest {

    /** 退回金额（元），必须 > 0 */
    @DecimalMin(value = "0.01", message = "退费金额必须大于 0")
    private BigDecimal amount;

    /** 退费业务单号 */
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
