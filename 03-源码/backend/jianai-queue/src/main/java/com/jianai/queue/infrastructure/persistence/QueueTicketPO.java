package com.jianai.queue.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 排队号持久化对象。对应数据字典表 {@code t_que_ticket}。
 *
 * <p>关键索引（DDL 中定义，此处为说明）：
 * <ul>
 *   <li>{@code uk_store_barber_date_seq (store_id, barber_id, biz_date, seq_no)} —— 同一技师同一天内序号唯一（按日递增）</li>
 *   <li>{@code uk_appointment_no (appointment_no)} —— 异步入队幂等去重（可空）</li>
 *   <li>{@code idx_store_status (store_id, status)} —— 门店活跃队列查询</li>
 * </ul>
 */
@TableName("t_que_ticket")
public class QueueTicketPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 票号，如 A012 */
    private String ticketNo;

    private Long storeId;

    private Long barberId;

    private Long memberId;

    /** 关联预约单号；散客为 null */
    private String appointmentNo;

    /** 队列内序号（同一 store+barber+biz_date 内递增） */
    private Integer seqNo;

    /** 排队业务日期：序号按日递增，唯一索引组成部分 */
    private LocalDate bizDate;

    /** 状态码：1 等待中 / 2 叫号中 / 3 服务中 / 4 已完成 / 5 已跳过 */
    private Integer status;

    /** 跳过次数 */
    private Integer skipCount;

    /** 签到时间 */
    private LocalDateTime checkinAt;

    private LocalDateTime queueAt;

    private LocalDateTime calledAt;

    public LocalDateTime getCalledAt() { return calledAt; }

    public void setCalledAt(LocalDateTime calledAt) { this.calledAt = calledAt; }

    private LocalDateTime serviceStartedAt;

    public LocalDateTime getServiceStartedAt() { return serviceStartedAt; }

    public void setServiceStartedAt(LocalDateTime serviceStartedAt) { this.serviceStartedAt = serviceStartedAt; }

    private LocalDateTime serviceEndsAt;

    public LocalDateTime getServiceEndsAt() { return serviceEndsAt; }

    public void setServiceEndsAt(LocalDateTime serviceEndsAt) { this.serviceEndsAt = serviceEndsAt; }

    public LocalDateTime getQueueAt() {
        return queueAt;
    }

    public void setQueueAt(LocalDateTime queueAt) {
        this.queueAt = queueAt;
    }

    @TableField(insertStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.NEVER,
            updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.NEVER)
    private Long activeMemberId;

    public Long getActiveMemberId() {
        return activeMemberId;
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

    public String getTicketNo() {
        return ticketNo;
    }

    public void setTicketNo(String ticketNo) {
        this.ticketNo = ticketNo;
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

    public String getAppointmentNo() {
        return appointmentNo;
    }

    public void setAppointmentNo(String appointmentNo) {
        this.appointmentNo = appointmentNo;
    }

    public Integer getSeqNo() {
        return seqNo;
    }

    public void setSeqNo(Integer seqNo) {
        this.seqNo = seqNo;
    }

    public LocalDate getBizDate() {
        return bizDate;
    }

    public void setBizDate(LocalDate bizDate) {
        this.bizDate = bizDate;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getSkipCount() {
        return skipCount;
    }

    public void setSkipCount(Integer skipCount) {
        this.skipCount = skipCount;
    }

    public LocalDateTime getCheckinAt() {
        return checkinAt;
    }

    public void setCheckinAt(LocalDateTime checkinAt) {
        this.checkinAt = checkinAt;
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
