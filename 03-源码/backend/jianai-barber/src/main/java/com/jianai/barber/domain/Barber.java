package com.jianai.barber.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 技师档案及在岗状态。 */
public class Barber {

    private Long id;

    /** 所属门店 ID（跨聚合引用，只存 ID） */
    private Long storeId;

    /** 技师姓名 */
    private String name;

    /** 联系电话 */
    private String phone;

    /** 职级，决定可承接的服务类型 */
    private BarberLevel level;

    /** 在岗状态 */
    private BarberStatus status;

    /** 综合评分，1~5 分，保留 1 位小数 */
    private BigDecimal rating;

    /** 累计完成服务单数 */
    private int totalServiceCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Barber() {
    }

    /**
     * 创建技师。
     *
     * <p>初始状态为「休息」而非「在岗」—— 新技师录入资料后
     * 需要店长确认排班才上岗，避免资料未录完就被顾客约到。
     */
    public static Barber create(Long storeId, String name, String phone, BarberLevel level) {
        Barber barber = new Barber();
        barber.storeId = requireId(storeId, "所属门店");
        barber.name = requireText(name, "技师姓名");
        barber.phone = requireText(phone, "联系电话");
        barber.level = level == null ? BarberLevel.BARBER : level;
        barber.status = BarberStatus.OFF_DUTY;
        barber.rating = new BigDecimal("5.0");
        barber.totalServiceCount = 0;
        return barber;
    }

    /** 从持久化状态还原 */
    public static Barber restore(Long id, Long storeId, String name, String phone,
                                 BarberLevel level, BarberStatus status,
                                 BigDecimal rating, int totalServiceCount,
                                 LocalDateTime createdAt, LocalDateTime updatedAt) {
        Barber barber = new Barber();
        barber.id = id;
        barber.storeId = storeId;
        barber.name = name;
        barber.phone = phone;
        barber.level = level;
        barber.status = status;
        barber.rating = rating;
        barber.totalServiceCount = totalServiceCount;
        barber.createdAt = createdAt;
        barber.updatedAt = updatedAt;
        return barber;
    }

    public void setStatus(BarberStatus status) {
        this.status = status;
    }

    public void setLevel(BarberLevel level) {
        this.level = level;
    }

    public void setRating(BigDecimal rating) {
        this.rating = rating;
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

    // ==================== getter ====================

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

    public BarberLevel getLevel() {
        return level;
    }

    public BarberStatus getStatus() {
        return status;
    }

    public BigDecimal getRating() {
        return rating;
    }

    public int getTotalServiceCount() {
        return totalServiceCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void assignId(Long id) {
        this.id = id;
    }
}
