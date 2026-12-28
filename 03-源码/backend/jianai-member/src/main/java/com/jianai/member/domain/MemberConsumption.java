package com.jianai.member.domain;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 一笔成功支付对应一条消费记录，退款保留原消费及冲销信息。 */
@Data
public class MemberConsumption {
    private Long id;
    private Long memberId;
    private String paymentNo;
    private String appointmentNo;
    private Long storeId;
    private String serviceName;
    private Integer payType;
    private BigDecimal amount;
    private Integer earnedPoints;
    private Boolean accountSettled;
    private Boolean refunded;
    private LocalDateTime refundedAt;
    private LocalDateTime createdAt;
}
