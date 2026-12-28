package com.jianai.appointment.dto;

import com.jianai.appointment.domain.review.BarberReview;

import java.time.format.DateTimeFormatter;

/**
 * 技师评价响应。
 */
public class ReviewResponse {

    public Long id;
    public Long appointmentId;
    public Long barberId;
    public Long memberId;
    public int score;
    public String content;
    public String createdAt;

    public static ReviewResponse from(BarberReview review) {
        ReviewResponse r = new ReviewResponse();
        r.id = review.getId();
        r.appointmentId = review.getAppointmentId();
        r.barberId = review.getBarberId();
        r.memberId = review.getMemberId();
        r.score = review.getScore();
        r.content = review.getContent();
        r.createdAt = review.getCreatedAt() == null ? null
                : review.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        return r;
    }
}
