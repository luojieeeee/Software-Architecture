package com.jianai.queue.domain;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 一次实际服务的项目快照及起止时间。 */
@Data
public class ServiceRecord {
    private Long id;
    private Long ticketId;
    private Long serviceId;
    private String serviceName;
    private BigDecimal originalAmount;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
