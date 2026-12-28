package com.jianai.appointment.domain;

import com.jianai.common.domain.Money;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 预约单持久化数据。 */
public class Appointment {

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

    @lombok.Getter @lombok.Setter
    private Integer orderSource = 0;
    @lombok.Getter @lombok.Setter
    private Long ticketId;
    @lombok.Getter @lombok.Setter
    private String reviewToken;

    private Long id;

    /** 预约单号，业务唯一，形如 AP20261024140001（对外展示用） */
    private String appointmentNo;

    private Long storeId;

    private Long barberId;

    private Long memberId;

    private Long serviceId;

    /** 预约日期 */
    private LocalDate appointmentDate;

    /** 开始时刻 */
    private LocalTime startTime;

    /** 结束时刻（按服务时长计算） */
    private LocalTime endTime;

    private AppointmentStatus status;

    /** 预约应付金额。取消时可能涉及退款，故必须记录 */
    private Money payAmount;

    /** 取消原因，仅取消时有值 */
    private String cancelReason;

    private String remark;

    /** 乐观锁版本号 */
    private int version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Appointment() {
    }

    /** 从持久化状态还原（供 infrastructure 装配） */
    public static Appointment restore(Long id, String appointmentNo, Long storeId, Long barberId,
                                      Long memberId, Long serviceId, LocalDate appointmentDate,
                                      LocalTime startTime, LocalTime endTime,
                                      AppointmentStatus status, Money payAmount,
                                      String cancelReason, int version,
                                      LocalDateTime createdAt, LocalDateTime updatedAt) {
        Appointment a = new Appointment();
        a.id = id;
        a.appointmentNo = appointmentNo;
        a.storeId = storeId;
        a.barberId = barberId;
        a.memberId = memberId;
        a.serviceId = serviceId;
        a.appointmentDate = appointmentDate;
        a.startTime = startTime;
        a.endTime = endTime;
        a.status = status;
        a.payAmount = payAmount;
        a.cancelReason = cancelReason;
        a.version = version;
        a.createdAt = createdAt;
        a.updatedAt = updatedAt;
        return a;
    }

    public void setSchedule(Long barberId, String barberName, LocalDate date, LocalTime start, LocalTime end) {
        this.barberId = barberId;
        this.barberName = barberName;
        this.appointmentDate = date;
        this.startTime = start;
        this.endTime = end;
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

    public AppointmentStatus getStatus() {
        return status;
    }

    public Money getPayAmount() {
        return payAmount;
    }

    public String getCancelReason() {
        return cancelReason;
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

    /** 由基础设施层在 insert 后回填自增 ID */
    public void assignId(Long id) {
        this.id = id;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
