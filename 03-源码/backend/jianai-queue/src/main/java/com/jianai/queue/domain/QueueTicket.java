package com.jianai.queue.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 排队票号及其持久化状态。 */
public class QueueTicket {

    private Long id;

    /** 票号，如 A012：前缀字母按技师分组，数字为队列内序号 */
    private String ticketNo;

    private Long storeId;

    private Long barberId;

    private Long memberId;

    /** 关联的预约单号；散客（walk-in）为 null */
    private String appointmentNo;

    /** 队列内序号（同一 store+barber+bizDate 内递增） */
    private int seqNo;

    /** 排队业务日期：序号按日递增，次日从 1 重新开始 */
    private LocalDate bizDate;

    private QueueStatus status;

    /** 跳过次数（≥2 自动标记爽约） */
    private int skipCount;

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

    private int version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private QueueTicket() {
    }

    /**
     * 工厂方法：创建排队号。
     *
     * @param ticketNo       票号（由应用层按技师分组生成，如 A012）
     * @param seqNo          队列内序号（当日）
     * @param bizDate        排队业务日期（序号按日递增的唯一约束组成部分）
     * @param appointmentNo  关联预约单号；散客传 null
     */
    public static QueueTicket create(String ticketNo, Long storeId, Long barberId, Long memberId,
                                    String appointmentNo, int seqNo, LocalDate bizDate) {
        QueueTicket t = new QueueTicket();
        t.ticketNo = requireText(ticketNo, "票号");
        t.storeId = requireId(storeId, "门店");
        t.barberId = requireId(barberId, "技师");
        t.memberId = memberId; // 散客可空
        t.appointmentNo = appointmentNo;
        t.seqNo = seqNo;
        t.checkinAt = LocalDateTime.now();
        t.bizDate = bizDate == null ? t.checkinAt.toLocalDate() : bizDate;
        t.status = QueueStatus.WAITING;
        t.skipCount = 0;
        t.queueAt = t.checkinAt;
        t.version = 0;
        return t;
    }

    /** 从持久化状态还原（供基础设施层装配） */
    public static QueueTicket restore(Long id, String ticketNo, Long storeId, Long barberId,
                                     Long memberId, String appointmentNo, int seqNo,
                                     LocalDate bizDate, QueueStatus status, int skipCount,
                                     LocalDateTime checkinAt, int version,
                                     LocalDateTime createdAt, LocalDateTime updatedAt) {
        QueueTicket t = new QueueTicket();
        t.id = id;
        t.ticketNo = ticketNo;
        t.storeId = storeId;
        t.barberId = barberId;
        t.memberId = memberId;
        t.appointmentNo = appointmentNo;
        t.seqNo = seqNo;
        t.bizDate = bizDate;
        t.status = status == null ? QueueStatus.SKIPPED : status;
        t.skipCount = skipCount;
        t.checkinAt = checkinAt;
        t.version = version;
        t.createdAt = createdAt;
        t.updatedAt = updatedAt;
        return t;
    }

    public void setStatus(QueueStatus status) {
        this.status = status;
    }

    public void setSkipCount(int skipCount) {
        this.skipCount = skipCount;
    }

    public void setQueueAt(LocalDateTime queueAt) {
        this.queueAt = queueAt;
    }

    public LocalDateTime getQueueAt() {
        return queueAt;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "不能为空");
        }
        return value.trim();
    }

    private static Long requireId(Long value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + "不能为空");
        }
        return value;
    }

    public Long getId() {
        return id;
    }

    public String getTicketNo() {
        return ticketNo;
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

    public String getAppointmentNo() {
        return appointmentNo;
    }

    public int getSeqNo() {
        return seqNo;
    }

    public LocalDate getBizDate() {
        return bizDate;
    }

    public QueueStatus getStatus() {
        return status;
    }

    public int getSkipCount() {
        return skipCount;
    }

    public LocalDateTime getCheckinAt() {
        return checkinAt;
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
}
