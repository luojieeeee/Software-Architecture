package com.jianai.queue.domain;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 技师服务历史只读投影，顾客手机号保持脱敏。 */
@Data
public class ServiceHistoryEntry {
    private Long id;
    private Long ticketId;
    private Long appointmentId;
    private Long memberId;
    private BigDecimal discountRate;
    private String reviewToken;
    private String ticketNo;
    private String appointmentNo;
    private String storeName;
    private String barberName;
    private String memberNo;
    private String phoneMasked;
    private String serviceName;
    private BigDecimal originalAmount;
    private BigDecimal payAmount;
    private Integer paymentStatus;
    private Integer payType;
    private Integer appointmentStatus;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Integer reviewScore;
    private String reviewContent;
}
