package com.jianai.appointment.dto;

import com.jianai.appointment.domain.Appointment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 预约输出 DTO。
 */
public class AppointmentResponse {

    @lombok.Getter @lombok.Setter
    private java.math.BigDecimal originalAmount;
    @lombok.Getter @lombok.Setter
    private java.math.BigDecimal discountRate;
    @lombok.Getter @lombok.Setter
    private Integer membershipType;
    @lombok.Getter @lombok.Setter
    private String serviceName;
    @lombok.Getter @lombok.Setter
    private String storeName;
    @lombok.Getter @lombok.Setter
    private String barberName;

    @lombok.Getter
    private Integer paymentStatus;
    @lombok.Getter
    private BigDecimal paidAmount = BigDecimal.ZERO;
    @lombok.Getter
    private Integer payType;
    @lombok.Getter
    private boolean reviewed;

    public void attach(com.jianai.appointment.domain.AppointmentSummary summary) {
        paymentStatus = summary.getPaymentStatus();
        paidAmount = summary.getPaidAmount();
        payType = summary.getPayType();
        reviewed = Boolean.TRUE.equals(summary.getReviewed());
    }

    @lombok.Getter @lombok.Setter
    private Integer orderSource = 0;
    @lombok.Getter @lombok.Setter
    private Long ticketId;

    @lombok.Getter
    private int version;

    private Long id;

    private String appointmentNo;

    private Long storeId;

    private Long barberId;

    private Long memberId;

    private Long serviceId;

    private LocalDate appointmentDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** 状态码 */
    private Integer status;

    /** 状态中文标签 */
    private String statusLabel;

    /** 预约应付金额 */
    private BigDecimal payAmount;

    private String cancelReason;

    private String remark;

    public String getRemark() {
        return remark;
    }

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public static AppointmentResponse from(Appointment appointment) {
        AppointmentResponse r = new AppointmentResponse();
        r.id = appointment.getId();
        r.version = appointment.getVersion();
        r.orderSource = appointment.getOrderSource();
        r.ticketId = appointment.getTicketId();
        r.originalAmount = appointment.getOriginalAmount();
        r.discountRate = appointment.getDiscountRate();
        r.membershipType = appointment.getMembershipType();
        r.serviceName = appointment.getServiceName();
        r.storeName = appointment.getStoreName();
        r.barberName = appointment.getBarberName();
        r.appointmentNo = appointment.getAppointmentNo();
        r.storeId = appointment.getStoreId();
        r.barberId = appointment.getBarberId();
        r.memberId = appointment.getMemberId();
        r.serviceId = appointment.getServiceId();
        r.appointmentDate = appointment.getAppointmentDate();
        r.startTime = appointment.getStartTime();
        r.endTime = appointment.getEndTime();
        r.status = appointment.getStatus().getCode();
        r.statusLabel = appointment.getStatus().getLabel();
        r.payAmount = appointment.getPayAmount().amount();
        r.cancelReason = appointment.getCancelReason();
        r.remark = appointment.getRemark();
        r.createdAt = appointment.getCreatedAt();
        r.updatedAt = appointment.getUpdatedAt();
        return r;
    }

    public Long getId() {
        return id;
    }

    public String getAppointmentNo() {
        return appointmentNo;
    }

    public Long getStoreId() {
        return storeId;
    }

    public Long getBarberId() {
        return barberId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public Integer getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public BigDecimal getPayAmount() {
        return payAmount;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
