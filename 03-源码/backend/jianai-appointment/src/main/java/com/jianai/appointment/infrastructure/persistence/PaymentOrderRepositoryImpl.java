package com.jianai.appointment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianai.appointment.domain.payment.PaymentOrder;
import com.jianai.appointment.domain.payment.PaymentOrderRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 支付单仓储实现（基础设施层）。
 */
@Slf4j
@Repository
public class PaymentOrderRepositoryImpl implements PaymentOrderRepository {

    private final PaymentOrderMapper mapper;

    private final PaymentOrderPOAssembler assembler;

    public PaymentOrderRepositoryImpl(PaymentOrderMapper mapper,
                                      PaymentOrderPOAssembler assembler) {
        this.mapper = mapper;
        this.assembler = assembler;
    }

    @Override
    public Optional<PaymentOrder> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<PaymentOrder> findByAppointmentId(Long appointmentId) {
        if (appointmentId == null) {
            return Optional.empty();
        }
        LambdaQueryWrapper<PaymentOrderPO> wrapper = new LambdaQueryWrapper<PaymentOrderPO>()
                .eq(PaymentOrderPO::getAppointmentId, appointmentId);
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(wrapper)));
    }

    @Override
    public PaymentOrder save(PaymentOrder order) {
        if (order.getId() == null) {
            return insert(order);
        }
        return update(order);
    }

    private PaymentOrder insert(PaymentOrder order) {
        PaymentOrderPO po = assembler.toNewPO(order);
        mapper.insert(po);
        order.assignId(po.getId());
        return order;
    }

    private PaymentOrder update(PaymentOrder order) {
        PaymentOrderPO existing = mapper.selectById(order.getId());
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "支付单不存在");
        }
        assembler.applyToExistingPO(order, existing);
        int affected = mapper.updateById(existing);
        if (affected == 0) {
            throw new BizException(ErrorCode.CONFLICT, "支付单已被修改，请刷新后重试");
        }
        return order;
    }
}
