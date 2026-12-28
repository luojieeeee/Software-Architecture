package com.jianai.appointment.domain.review;

import java.util.List;
import java.util.Optional;

/**
 * 技师评价仓储端口（领域层定义，基础设施层实现）。
 */
public interface ReviewRepository {

    /** 按预约查询评价（同一预约仅一条） */
    Optional<BarberReview> findByAppointmentId(Long appointmentId);

    /** 按技师查询全部评价（用于评分聚合与展示） */
    List<BarberReview> listByBarber(Long barberId);

    /** 保存（新增或更新，乐观锁由 @Version 托管） */
    BarberReview save(BarberReview review);
}
