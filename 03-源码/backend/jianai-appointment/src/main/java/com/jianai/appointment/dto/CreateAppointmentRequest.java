package com.jianai.appointment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 创建预约请求。
 *
 * <p>刻意**不含**结束时间 —— 结束时间由服务时长推导
 * （{@code startTime + service.durationMinutes}）。若让前端传，
 * 就会出现「传了 60 分钟服务但结束时间只给 30 分钟」的脏数据。
 */
public class CreateAppointmentRequest {

    @NotNull(message = "门店不能为空")
    private Long storeId;

    @NotNull(message = "技师不能为空")
    private Long barberId;

    @NotNull(message = "服务项目不能为空")
    private Long serviceId;

    /**
     * 会员 ID。
     *
     * <p><b>不在此处做 @NotNull 校验</b>：顾客端该值由服务端从 JWT 派生
     * （{@code current.memberId()}），若强制请求体必填，顾客请求会因
     * 「到达服务层前就被控制器校验拦截」而 400。非顾客账号（店员代客预约）
     * 才需在请求体中携带，缺失时由应用层抛出明确的 400。
     */
    private Long memberId;

    @NotNull(message = "预约日期不能为空")
    private LocalDate appointmentDate;

    /** 开始时刻，格式 HH:mm */
    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    /** 备注（如「想换个发型，参考图已发」） */
    @Size(max = 100, message = "备注最多 100 字")
    private String remark;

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

    public Long getServiceId() {
        return serviceId;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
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

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
