package com.jianai.member.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 积分扣减请求（兑换礼品 / 冲正，FR-12）。
 */
public class PointsDeductRequest {

    /** 扣减积分数，必须 > 0 */
    @Min(value = 1, message = "扣减积分必须大于 0")
    private int points;

    /** 业务单号 / 原因（如「兑换洗发水」） */
    @NotBlank(message = "原因不能为空")
    private String bizNo;

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {
        this.points = points;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }
}
