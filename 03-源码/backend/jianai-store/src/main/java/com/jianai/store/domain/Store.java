package com.jianai.store.domain;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** 门店档案及营业状态。 */
public class Store {

    /** 门店 ID */
    private Long id;

    /** 门店编码，全局唯一（唯一索引 uk_store_code 保证） */
    private String code;

    /** 门店名称 */
    private String name;

    /** 详细地址 */
    private String address;

    /** 联系电话 */
    private String phone;

    /** 每日开门时间 */
    private LocalTime openTime;

    /** 每日关门时间。允许小于 openTime，表示跨午夜营业（如 10:00 → 02:00） */
    private LocalTime closeTime;

    /** 门店状态：营业中 / 已停业 */
    private StoreStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    // ==================== 构造 ====================

    private Store() {
        // 禁止外部直接 new，必须走工厂方法，保证不变量被校验
    }

    /**
     * 创建门店（工厂方法）。
     *
     * <p>集中在此处做**创建期不变量**校验，避免校验逻辑散落到 Controller/Service。
     *
     * @throws IllegalArgumentException 违反不变量时
     */
    public static Store create(String code, String name, String address, String phone,
                               LocalTime openTime, LocalTime closeTime) {
        Store store = new Store();
        store.code = requireText(code, "门店编码");
        store.name = requireText(name, "门店名称");
        store.address = requireText(address, "门店地址");
        store.phone = requireText(phone, "联系电话");
        store.openTime = requireTime(openTime, "开门时间");
        store.closeTime = requireTime(closeTime, "关门时间");
        store.status = StoreStatus.OPEN;
        return store;
    }

    /**
     * 从持久化状态还原（供 infrastructure 层装配）。
     *
     * <p>刻意不暴露为 public setter：外部只能通过业务方法修改状态，
     * 但仓储需要把数据库原样读回来，因此提供这个受控入口。
     */
    public static Store restore(Long id, String code, String name, String address, String phone,
                                LocalTime openTime, LocalTime closeTime, StoreStatus status,
                                LocalDateTime createdAt, LocalDateTime updatedAt) {
        Store store = new Store();
        store.id = id;
        store.code = code;
        store.name = name;
        store.address = address;
        store.phone = phone;
        store.openTime = openTime;
        store.closeTime = closeTime;
        store.status = status;
        store.createdAt = createdAt;
        store.updatedAt = updatedAt;
        return store;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setOpenTime(LocalTime openTime) {
        this.openTime = openTime;
    }

    public void setCloseTime(LocalTime closeTime) {
        this.closeTime = closeTime;
    }

    public void setStatus(StoreStatus status) {
        this.status = status;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "不能为空");
        }
        return value.trim();
    }

    private static LocalTime requireTime(LocalTime value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + "不能为空");
        }
        return value;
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

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public StoreStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /** 由基础设施层在落库后回填 ID（MyBatis-Plus 自增主键场景）。 */
    public void assignId(Long id) {
        this.id = id;
    }
}
