package com.jianai.appointment.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 预约持久化对象。对应数据字典表 {@code t_ap_appointment}。
 *
 * <p>关键索引（DDL 中定义，此处为说明）：
 * <ul>
 *   <li>{@code uk_active_slot (active_slot_key)} —— 防超卖的**最终防线**，
 *       并发下唯一能保证不重复的机制。{@code active_slot_key} 为生成列：
 *       仅 PENDING/CONFIRMED/IN_SERVICE 且未软删的行非空，终态/软删行为 NULL
 *       （MySQL 唯一索引不约束 NULL）→ 终态预约的时段可被重新预约，
 *       与 {@code findOccupyingByBarberAndDate} 的占用口径一致（V10 修复）</li>
 *   <li>{@code idx_member_date (member_id, appointment_date)} —— 顾客查「我的预约」</li>
 *   <li>{@code idx_store_date_status (store_id, appointment_date, status)}
 *       —— 门店日视图</li>
 * </ul>
 */
@TableName("t_ap_appointment")
public class AppointmentPO {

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

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 预约单号，业务唯一 */
    private String appointmentNo;

    private Long storeId;

    private Long barberId;

    private Long memberId;

    private Long serviceId;

    /** 预约日期 */
    private LocalDate appointmentDate;

    /** 开始时刻 */
    private LocalTime startTime;

    /** 结束时刻 */
    private LocalTime endTime;

    /** 状态码：0 待确认 / 1 已确认 / 2 服务中 / 3 已完成 / 4 已取消 / 5 已爽约 / 6 待支付 */
    private Integer status;

    /** 预约应付金额 DECIMAL(12,2) */
    private BigDecimal payAmount;

    /** 取消原因 */
    private String cancelReason;

    private String remark;

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    @Version
    private Integer version;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAppointmentNo() {
        return appointmentNo;
    }

    public void setAppointmentNo(String appointmentNo) {
        this.appointmentNo = appointmentNo;
    }

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public Long getBarberId() {
        return barberId;
    }

    public void setBarberId(Long barberId) {
        this.barberId = barberId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public void setAppointmentDate(LocalDate appointmentDate) {
        this.appointmentDate = appointmentDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public BigDecimal getPayAmount() {
        return payAmount;
    }

    public void setPayAmount(BigDecimal payAmount) {
        this.payAmount = payAmount;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
