package com.jianai.appointment.dto;

import com.jianai.appointment.domain.payment.PaymentOrder;

import java.time.format.DateTimeFormatter;

/**
 * 支付单响应（对外暴露 code + label 双字段，符合全局响应契约）。
 */
public class PaymentResponse {

    public java.util.List<Integer> availablePayTypes;
    public Long id;

    public String paymentNo;
    public Long appointmentId;
    public int payType;
    public String payTypeLabel;
    public String amount;
    public int status;
    public String statusLabel;
    public String paidAt;
    public String refundAmount;

    public static PaymentResponse from(PaymentOrder order) {
        PaymentResponse r = new PaymentResponse();
        r.id = order.getId();
        r.paymentNo = order.getPaymentNo();
        r.appointmentId = order.getAppointmentId();
        r.payType = order.getPayType().getCode();
        r.payTypeLabel = order.getPayType().getLabel();
        r.amount = order.getAmount().toPlainString();
        r.status = order.getStatus().getCode();
        r.statusLabel = order.getStatus().getLabel();
        r.paidAt = order.getPaidAt() == null
                ? null : order.getPaidAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        r.refundAmount = order.getRefundAmount() == null
                ? null : order.getRefundAmount().toPlainString();
        return r;
    }
}
