package com.jianai.barber.dto;

import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 技师输出 DTO。
 */
public class BarberResponse {

    private Long id;

    private Long storeId;

    private String name;

    private String phone;

    /** 职级码 */
    private Integer level;

    /** 职级中文标签 */
    private String levelLabel;

    /** 在岗状态码 */
    private Integer status;

    /** 在岗状态中文标签 */
    private String statusLabel;

    private BigDecimal rating;

    private Integer totalServiceCount;

    /** 是否可被预约，顾客端据此高亮显示 */
    private boolean bookable;

    private boolean serving;

    public boolean isServing() {
        return serving;
    }

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public static BarberResponse from(Barber barber, boolean serving) {
        BarberResponse r = new BarberResponse();
        r.id = barber.getId();
        r.storeId = barber.getStoreId();
        r.name = barber.getName();
        r.phone = barber.getPhone();
        r.level = barber.getLevel().getCode();
        r.levelLabel = barber.getLevel().getLabel();
        r.status = barber.getStatus().getCode();
        r.statusLabel = barber.getStatus().getLabel();
        r.rating = barber.getRating();
        r.totalServiceCount = barber.getTotalServiceCount();
        r.serving = serving;
        r.bookable = barber.getStatus() == BarberStatus.ON_DUTY;
        r.createdAt = barber.getCreatedAt();
        r.updatedAt = barber.getUpdatedAt();
        return r;
    }

    public Long getId() {
        return id;
    }

    public Long getStoreId() {
        return storeId;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public Integer getLevel() {
        return level;
    }

    public String getLevelLabel() {
        return levelLabel;
    }

    public Integer getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public BigDecimal getRating() {
        return rating;
    }

    public Integer getTotalServiceCount() {
        return totalServiceCount;
    }

    public boolean isBookable() {
        return bookable;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
