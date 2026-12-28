package com.jianai.service.dto;

import com.jianai.service.domain.ServiceItem;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 服务项目输出 DTO。
 */
public class ServiceItemResponse {

    private Long id;

    private String code;

    private String name;

    private Long categoryId;

    /** 价格（元） */
    private BigDecimal price;

    /** 服务时长（分钟）。顾客端展示「约 60 分钟」，预约时段按此切分 */
    private Integer durationMinutes;

    private Integer status;

    private String statusLabel;

    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public static ServiceItemResponse from(ServiceItem item) {
        ServiceItemResponse r = new ServiceItemResponse();
        r.id = item.getId();
        r.code = item.getCode();
        r.name = item.getName();
        r.categoryId = item.getCategoryId();
        r.price = item.getPrice().amount();
        r.durationMinutes = item.getDurationMinutes();
        r.status = item.getStatus().getCode();
        r.statusLabel = item.getStatus().getLabel();
        r.description = item.getDescription();
        r.createdAt = item.getCreatedAt();
        r.updatedAt = item.getUpdatedAt();
        return r;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public Integer getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
