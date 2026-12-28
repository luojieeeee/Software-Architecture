package com.jianai.queue.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 到店签到入队请求（FR-16）。
 *
 * <p><b>memberId 不强制 @NotNull：</b>顾客端该值由服务端从 JWT 派生
 * （{@code current.memberId()}），散客（walk-in）由店员代登记时可为空。
 *
 * <p><b>appointmentNo 可选：</b>有预约的顾客带入预约单号，用于异步入队的
 * 幂等去重（同一预约不重复发号）；散客留空。
 */
public class CheckinRequest {

    @NotNull(message = "门店不能为空")
    private Long storeId;

    @NotNull(message = "技师不能为空")
    private Long barberId;

    /** 会员 ID；顾客端由服务端从 JWT 派生，散客可空 */
    private Long memberId;

    /** 关联预约单号；散客为 null */
    private String appointmentNo;

    /** 备注（如「想烫个头发」） */
    private String note;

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

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
