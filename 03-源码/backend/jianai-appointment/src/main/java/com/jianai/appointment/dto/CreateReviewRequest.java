package com.jianai.appointment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 创建评价请求（FR-06）。
 *
 * <p>barberId 不出现在请求体：由服务端从预约推导，避免顾客篡改评价对象。
 * 评分 1–5 由 {@code @Min/@Max} 在入口处拦截。
 */
public class CreateReviewRequest {

    @NotNull(message = "预约 ID 不能为空")
    private Long appointmentId;

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分最低 1 分")
    @Max(value = 5, message = "评分最高 5 分")
    private Integer score;

    /** 评价内容，最多 500 字 */
    private String content;

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
