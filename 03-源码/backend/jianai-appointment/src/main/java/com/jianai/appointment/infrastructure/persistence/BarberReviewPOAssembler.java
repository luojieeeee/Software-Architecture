package com.jianai.appointment.infrastructure.persistence;

import com.jianai.appointment.domain.review.BarberReview;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * BarberReview 领域对象 ⇄ BarberReviewPO 转换器。
 */
@Component
public class BarberReviewPOAssembler {

    public BarberReview toDomain(BarberReviewPO po) {
        if (po == null) {
            return null;
        }
        return BarberReview.restore(
                po.getId(),
                po.getAppointmentId(),
                po.getBarberId(),
                po.getMemberId(),
                po.getScore() == null ? 0 : po.getScore(),
                po.getContent(),
                po.getVersion() == null ? 0 : po.getVersion(),
                po.getCreatedAt(),
                po.getUpdatedAt());
    }

    public BarberReviewPO toNewPO(BarberReview review) {
        BarberReviewPO po = new BarberReviewPO();
        po.setAppointmentId(review.getAppointmentId());
        po.setBarberId(review.getBarberId());
        po.setMemberId(review.getMemberId());
        po.setScore(review.getScore());
        po.setContent(review.getContent());
        return po;
    }

    public void applyToExistingPO(BarberReview review, BarberReviewPO po) {
        po.setScore(review.getScore());
        po.setContent(review.getContent());
    }
}
