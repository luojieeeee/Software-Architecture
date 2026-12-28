package com.jianai.appointment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianai.appointment.domain.review.BarberReview;
import com.jianai.appointment.domain.review.ReviewRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 技师评价仓储实现（基础设施层）。
 *
 * <p>新增时的 {@code DuplicateKeyException} 来自 {@code uk_appointment_review}
 * 唯一约束——同一预约重复评价由数据库兜底拦截，转换为业务语义异常。
 */
@Slf4j
@Repository
public class BarberReviewRepositoryImpl implements ReviewRepository {

    private final BarberReviewMapper mapper;

    private final BarberReviewPOAssembler assembler;

    public BarberReviewRepositoryImpl(BarberReviewMapper mapper,
                                     BarberReviewPOAssembler assembler) {
        this.mapper = mapper;
        this.assembler = assembler;
    }

    @Override
    public Optional<BarberReview> findByAppointmentId(Long appointmentId) {
        if (appointmentId == null) {
            return Optional.empty();
        }
        LambdaQueryWrapper<BarberReviewPO> wrapper = new LambdaQueryWrapper<BarberReviewPO>()
                .eq(BarberReviewPO::getAppointmentId, appointmentId);
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(wrapper)));
    }

    @Override
    public List<BarberReview> listByBarber(Long barberId) {
        if (barberId == null) {
            return List.of();
        }
        LambdaQueryWrapper<BarberReviewPO> wrapper = new LambdaQueryWrapper<BarberReviewPO>()
                .eq(BarberReviewPO::getBarberId, barberId)
                .orderByDesc(BarberReviewPO::getCreatedAt);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public BarberReview save(BarberReview review) {
        if (review.getId() == null) {
            return insert(review);
        }
        return update(review);
    }

    private BarberReview insert(BarberReview review) {
        BarberReviewPO po = assembler.toNewPO(review);
        try {
            mapper.insert(po);
        } catch (DuplicateKeyException e) {
            log.warn("同一预约重复评价被数据库唯一索引拦截 appointmentId={}", review.getAppointmentId());
            throw new BizException(ErrorCode.BAD_REQUEST, "该预约已评价");
        }
        review.assignId(po.getId());
        return review;
    }

    private BarberReview update(BarberReview review) {
        BarberReviewPO existing = mapper.selectById(review.getId());
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "评价不存在");
        }
        assembler.applyToExistingPO(review, existing);
        mapper.updateById(existing);
        return review;
    }
}
