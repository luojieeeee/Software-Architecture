package com.jianai.queue.dto;

import com.jianai.queue.domain.QueueTicket;

import java.time.LocalDateTime;

/**
 * 排队号输出 DTO。
 */
public class QueueResponse {

    private Long id;

    private String ticketNo;

    private Long storeId;

    private Long barberId;

    private Long memberId;

    private String appointmentNo;

    private Integer status;

    private String statusLabel;

    private Integer seqNo;

    private Integer skipCount;

    private LocalDateTime checkinAt;

    private LocalDateTime calledAt;

    private LocalDateTime serviceEndsAt;

    public LocalDateTime getCalledAt() {
        return calledAt;
    }

    public LocalDateTime getServiceEndsAt() {
        return serviceEndsAt;
    }

    public static QueueResponse from(QueueTicket t) {
        QueueResponse r = new QueueResponse();
        r.id = t.getId();
        r.ticketNo = t.getTicketNo();
        r.storeId = t.getStoreId();
        r.barberId = t.getBarberId();
        r.memberId = t.getMemberId();
        r.appointmentNo = t.getAppointmentNo();
        r.status = t.getStatus().getCode();
        r.statusLabel = t.getStatus().getLabel();
        r.seqNo = t.getSeqNo();
        r.skipCount = t.getSkipCount();
        r.checkinAt = t.getCheckinAt();
        r.calledAt = t.getCalledAt();
        r.serviceEndsAt = t.getServiceEndsAt();
        return r;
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

    public Integer getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public Integer getSeqNo() {
        return seqNo;
    }

    public Integer getSkipCount() {
        return skipCount;
    }

    public LocalDateTime getCheckinAt() {
        return checkinAt;
    }
}
