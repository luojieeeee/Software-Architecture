package com.jianai.appointment.infrastructure.persistence;

import com.jianai.appointment.domain.payment.PayType;
import com.jianai.appointment.domain.payment.PaymentOrder;
import com.jianai.appointment.domain.payment.PaymentStatus;
import com.jianai.common.domain.Money;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PaymentOrder 领域对象 ⇄ PaymentOrderPO 转换器。
 */
@Component
public class PaymentOrderPOAssembler {

    public PaymentOrder toDomain(PaymentOrderPO po) {
        if (po == null) {
            return null;
        }
        return PaymentOrder.restore(
                po.getId(),
                po.getPaymentNo(),
                po.getAppointmentId(),
                PayType.fromCode(po.getPayType()),
                po.getAmount() == null ? Money.zero() : new Money(po.getAmount()),
                PaymentStatus.fromCode(po.getStatus()),
                po.getPaidAt(),
                po.getRefundAmount() == null ? null : new Money(po.getRefundAmount()),
                po.getVersion() == null ? 0 : po.getVersion(),
                po.getCreatedAt(),
                po.getUpdatedAt());
    }

    /** 领域对象 → 新 PO（不含 id/version/审计字段） */
    public PaymentOrderPO toNewPO(PaymentOrder order) {
        PaymentOrderPO po = new PaymentOrderPO();
        po.setPaymentNo(order.getPaymentNo());
        po.setAppointmentId(order.getAppointmentId());
        po.setPayType(order.getPayType().getCode());
        po.setAmount(order.getAmount().amount());
        po.setStatus(order.getStatus().getCode());
        return po;
    }

    /** 同步可变字段到已有 PO（不碰 id/version/审计字段，不碰不可变字段） */
    public void applyToExistingPO(PaymentOrder order, PaymentOrderPO po) {
        po.setPayType(order.getPayType().getCode());
        po.setStatus(order.getStatus().getCode());
        po.setPaidAt(order.getPaidAt());
        po.setRefundAmount(order.getRefundAmount() == null ? null : order.getRefundAmount().amount());
        // appointmentId / amount 创建后不可变，支付方式可在未支付时重选
    }
}
