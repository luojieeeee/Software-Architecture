package com.jianai.appointment.domain;

import lombok.Data;
import java.math.BigDecimal;

/** 预约列表关联支付及评价的只读投影。 */
@Data
public class AppointmentSummary {
    private Long appointmentId;
    private Integer paymentStatus;
    private BigDecimal paidAmount;
    private Integer payType;
    private Boolean reviewed;
}
