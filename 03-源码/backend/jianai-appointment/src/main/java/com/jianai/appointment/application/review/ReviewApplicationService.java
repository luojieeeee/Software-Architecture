package com.jianai.appointment.application.review;

import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.appointment.domain.review.BarberReview;
import com.jianai.appointment.domain.review.ReviewRepository;
import com.jianai.appointment.dto.CreateReviewRequest;
import com.jianai.appointment.dto.ReviewResponse;
import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * 评价应用服务（review 域核心用例，FR-06）。
 *
 * <p><b>本服务置于 appointment 模块</b>（与 payment 同），因为评价须校验
 * 预约状态、且要聚合更新技师评分——appointment 已单向依赖 barber，
 * 故无循环依赖风险；反之若放 barber 模块则须反向依赖 appointment（禁止）。
 *
 * <p><b>数据级校验：</b>评价人须为预约本人（防止代他人刷好评/差评），
 * 且预约须处于 {@code COMPLETED(3)} 终态；店长查评价须限定本店技师。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewApplicationService {

    private final ReviewRepository reviewRepository;

    private final AppointmentRepository appointmentRepository;

    private final BarberRepository barberRepository;

    /** 创建评价（仅顾客本人、已完成预约、每预约一次） */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReviewResponse create(CreateReviewRequest request) {
        Long memberId = CurrentUserHolder.getOrAnonymous().memberId();
        if (memberId == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅顾客可评价");
        }
        Appointment appt = appointmentRepository.findById(request.getAppointmentId())
                .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
        if (!Objects.equals(memberId, appt.getMemberId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能评价本人参与的预约");
        }
        if (appt.getStatus().getCode() != AppointmentStatus.COMPLETED.getCode()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅已完成的预约可评价");
        }

        Barber barber = barberRepository.findByIdForUpdate(appt.getBarberId())
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        BarberReview review = BarberReview.create(
                appt.getId(), appt.getBarberId(), memberId,
                request.getScore(), request.getContent());
        try {
            reviewRepository.save(review);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该预约已评价");
        }

        // 评价落库后聚合更新技师综合评分（FR-06「评分」）
        aggregateBarberScore(barber);
        log.info("评价创建成功 appointmentId={} barberId={} score={} memberId={}",
                appt.getId(), appt.getBarberId(), request.getScore(), memberId);
        return ReviewResponse.from(review);
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> receipt(String token) {
        Appointment order = anonymousOrder(token);
        return java.util.Map.of("serviceName", order.getServiceName(), "storeName", order.getStoreName(),
                "barberName", order.getBarberName(), "completed", order.getStatus() == AppointmentStatus.COMPLETED,
                "reviewed", reviewRepository.findByAppointmentId(order.getId()).isPresent());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reviewReceipt(String token, com.jianai.appointment.dto.WalkInReviewRequest request) {
        Appointment found = anonymousOrder(token);
        Barber barber = barberRepository.findByIdForUpdate(found.getBarberId()).orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        Appointment order = appointmentRepository.findByIdForUpdate(found.getId()).orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
        if (order.getStatus() != AppointmentStatus.COMPLETED) throw new BizException(ErrorCode.CONFLICT, "服务结束且结清款项后可自愿评价");
        reviewRepository.save(BarberReview.create(order.getId(), order.getBarberId(), null, request.score(), request.content()));
        aggregateBarberScore(barber);
    }

    private Appointment anonymousOrder(String token) {
        if (token == null || !token.matches("[a-f0-9]{32}")) throw new BizException(ErrorCode.NOT_FOUND, "评价凭证无效");
        Appointment order = appointmentRepository.findByReviewToken(token).orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "评价凭证无效"));
        if (order.getMemberId() != null || !Integer.valueOf(1).equals(order.getOrderSource())) throw new BizException(ErrorCode.NOT_FOUND);
        return order;
    }

    /** 按技师查询评价列表（店长限本店） */
    @Transactional(readOnly = true)
    public List<ReviewResponse> listByBarber(Long barberId) {
        if (RoleCode.MANAGER.name().equals(CurrentUserHolder.getOrAnonymous().role())) {
            Barber barber = barberRepository.findById(barberId)
                    .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
            Long storeId = CurrentUserHolder.getOrAnonymous().storeId();
            if (storeId == null || !storeId.equals(barber.getStoreId())) {
                throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
            }
        }
        return reviewRepository.listByBarber(barberId).stream()
                .map(ReviewResponse::from)
                .toList();
    }

    /** 重新计算并写回技师综合评分（全部评价的平均分） */
    private void aggregateBarberScore(Barber barber) {
        List<BarberReview> reviews = reviewRepository.listByBarber(barber.getId());
        int total = reviews.stream().mapToInt(BarberReview::getScore).sum();
        barber.setRating(BigDecimal.valueOf(total).divide(BigDecimal.valueOf(reviews.size()), 1, RoundingMode.HALF_UP));
        barberRepository.save(barber);
    }
}
