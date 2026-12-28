package com.jianai.appointment.domain.payment;

import com.jianai.common.domain.Money;

import java.time.LocalDateTime;

/** 支付单持久化数据。 */
public class PaymentOrder {

    private Long id;
    private String paymentNo;
    private Long appointmentId;
    private PayType payType;
    private Money amount;
    private PaymentStatus status;
    private LocalDateTime paidAt;
    private Money refundAmount;
    private int version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private PaymentOrder() {
    }

    /** 工厂：新建待支付单（随预约创建） */
    public static PaymentOrder create(String paymentNo, Long appointmentId,
                                      Money amount, PayType payType) {
        PaymentOrder o = new PaymentOrder();
        o.paymentNo = paymentNo;
        o.appointmentId = appointmentId;
        o.amount = amount;
        o.payType = payType;
        o.status = PaymentStatus.CREATED;
        return o;
    }

    /** 工厂：从持久层重建（含全部字段，含审计与版本） */
    public static PaymentOrder restore(Long id, String paymentNo, Long appointmentId,
                                       PayType payType, Money amount, PaymentStatus status,
                                       LocalDateTime paidAt, Money refundAmount, int version,
                                       LocalDateTime createdAt, LocalDateTime updatedAt) {
        PaymentOrder o = new PaymentOrder();
        o.id = id;
        o.paymentNo = paymentNo;
        o.appointmentId = appointmentId;
        o.payType = payType;
        o.amount = amount;
        o.status = status;
        o.paidAt = paidAt;
        o.refundAmount = refundAmount;
        o.version = version;
        o.createdAt = createdAt;
        o.updatedAt = updatedAt;
        return o;
    }

    public void setPayType(PayType payType) { this.payType = payType; }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public void setRefundAmount(Money refundAmount) {
        this.refundAmount = refundAmount;
    }

    public Long getId() {
        return id;
    }

    public void assignId(Long id) {
        this.id = id;
    }

    public String getPaymentNo() {
        return paymentNo;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public PayType getPayType() {
        return payType;
    }

    public Money getAmount() {
        return amount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public Money getRefundAmount() {
        return refundAmount;
    }

    public int getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
