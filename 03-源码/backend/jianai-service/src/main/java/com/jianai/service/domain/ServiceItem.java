package com.jianai.service.domain;

import com.jianai.common.domain.Money;

import java.time.LocalDateTime;

/**
 * 服务项目聚合根（理发服务，如「洗剪吹」「染烫」）。
 *
 * <p><b>命名澄清：</b>本模块名为 service 指「服务项目」，
 * 与四层架构中的 application 业务逻辑层无关。
 *
 * <p>服务时长是预约时段切分的依据（appointment 模块依赖它），
 * 价格是实付金额的来源。两者都是**业务不变量**，不能是任意值。
 */
public class ServiceItem {

    private Long id;

    /** 服务编码，唯一 */
    private String code;

    /** 服务名称 */
    private String name;

    /** 分类 ID（如 洗护/剪发/染烫/造型） */
    private Long categoryId;

    /** 标准价格 */
    private Money price;

    /** 服务时长（分钟）。预约时段按此切分 */
    private int durationMinutes;

    /** 上架状态 */
    private ServiceStatus status;

    /** 服务描述 */
    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private ServiceItem() {
    }

    /**
     * 创建服务项目。
     *
     * <p>时长限制 15~480 分钟：短于 15 分钟的「服务」没有调度意义，
     * 长于 8 小时不应作为单次预约（应拆分为多次）。
     */
    public static ServiceItem create(String code, String name, Long categoryId,
                                     Money price, int durationMinutes, String description) {
        ServiceItem item = new ServiceItem();
        item.code = requireText(code, "服务编码");
        item.name = requireText(name, "服务名称");
        item.categoryId = categoryId;
        item.price = price == null ? Money.zero() : price;
        item.durationMinutes = requireDuration(durationMinutes);
        item.status = ServiceStatus.ON_SALE;
        item.description = description;
        return item;
    }

    /** 从持久化状态还原 */
    public static ServiceItem restore(Long id, String code, String name, Long categoryId,
                                      Money price, int durationMinutes,
                                      ServiceStatus status, String description,
                                      LocalDateTime createdAt, LocalDateTime updatedAt) {
        ServiceItem item = new ServiceItem();
        item.id = id;
        item.code = code;
        item.name = name;
        item.categoryId = categoryId;
        item.price = price;
        item.durationMinutes = durationMinutes;
        item.status = status;
        item.description = description;
        item.createdAt = createdAt;
        item.updatedAt = updatedAt;
        return item;
    }

    public void setStatus(ServiceStatus status) {
        this.status = status;
    }

    private static int requireDuration(int minutes) {
        if (minutes < 15 || minutes > 480) {
            throw new IllegalArgumentException("服务时长必须在 15~480 分钟之间");
        }
        return minutes;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "不能为空");
        }
        return value.trim();
    }

    // ==================== getter ====================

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

    public Money getPrice() {
        return price;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public ServiceStatus getStatus() {
        return status;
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

    public void assignId(Long id) {
        this.id = id;
    }
}
