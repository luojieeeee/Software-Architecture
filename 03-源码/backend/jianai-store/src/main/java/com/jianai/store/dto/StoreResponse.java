package com.jianai.store.dto;

import com.jianai.store.domain.Store;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 门店输出 DTO。
 *
 * <p><b>为什么不直接返回领域实体：</b>
 * 1. 领域实体含 {@code assignId} 等内部方法，序列化出去会把内部能力暴露给前端
 * 2. 实体字段变化会直接破坏接口契约，前端跟着崩
 * 3. 有些字段需要加工后输出（如把 openTime + closeTime 拼成可读字符串）
 *
 * <p>DTO 是**稳定的对外契约**，实体是**可自由演化的内部模型**。
 */
public class StoreResponse {

    private Long id;

    private String code;

    private String name;

    private String address;

    private String phone;

    private LocalTime openTime;

    private LocalTime closeTime;

    /** 状态码：0 已停业 / 1 营业中 */
    private Integer status;

    /** 状态中文标签，前端直接渲染，省去自己维护映射表 */
    private String statusLabel;

    /** 是否跨午夜营业，前端可据此展示 "次日 02:00 结束" */
    private boolean overnight;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 领域对象 → 响应 DTO */
    public static StoreResponse from(Store store) {
        StoreResponse r = new StoreResponse();
        r.id = store.getId();
        r.code = store.getCode();
        r.name = store.getName();
        r.address = store.getAddress();
        r.phone = store.getPhone();
        r.openTime = store.getOpenTime();
        r.closeTime = store.getCloseTime();
        r.status = store.getStatus().getCode();
        r.statusLabel = store.getStatus().getLabel();
        r.overnight = store.getCloseTime().isBefore(store.getOpenTime());
        r.createdAt = store.getCreatedAt();
        r.updatedAt = store.getUpdatedAt();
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

    public Integer getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public boolean isOvernight() {
        return overnight;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
