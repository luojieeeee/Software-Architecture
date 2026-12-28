package com.jianai.appointment.domain.payment;

import java.util.Optional;

/**
 * 支付单仓储端口（领域层定义，基础设施层实现）。
 */
public interface PaymentOrderRepository {

    /** 按关联预约查询支付单（一个预约对应一个支付单） */
    Optional<PaymentOrder> findByAppointmentId(Long appointmentId);

    /** 按支付单 ID 查询 */
    Optional<PaymentOrder> findById(Long id);

    /** 保存（新增或更新，乐观锁由 MyBatis-Plus @Version 托管） */
    PaymentOrder save(PaymentOrder order);
}
