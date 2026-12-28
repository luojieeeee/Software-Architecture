package com.jianai.member.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 储值充值请求（FR-11）。
 *
 * <p><b>只收实付金额，赠额由服务端按档位计算</b>——
 * {@code Member.giftFor}。前端若传赠额字段一律忽略，防止改包刷余额。
 */
public class RechargeRequest {

    /** 实付金额（元），必须 > 0 */
    @DecimalMin(value = "0.01", message = "充值金额必须大于 0")
    @NotNull(message = "请填写充值金额")
    @DecimalMax(value = "100000", message = "单次充值最多 100000 元")
    @Digits(integer = 6, fraction = 2, message = "充值金额最多两位小数")
    private BigDecimal amount;

    /** 充值业务单号（对账/幂等排查用，如支付渠道流水号） */
    @NotBlank(message = "业务单号不能为空")
    @Size(max = 64, message = "业务单号最多 64 个字符")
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
