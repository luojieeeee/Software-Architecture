package com.jianai.store.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 门店持久化对象（Persistence Object）。
 *
 * <p><b>为什么不让领域实体直接映射表：</b>
 * 领域模型关注业务语义，持久化模型关注存储细节（逻辑删除、乐观锁版本、
 * 自动填充时间）。两者变化频率不同 —— 加一个缓存字段不该改动聚合根，
 * 改一条业务规则也不该牵动表结构。分离后各自演化。
 *
 * <p>对应数据字典：04-数据架构视图.md §4.3 表 {@code t_st_store}
 */
@TableName("t_st_store")
public class StorePO {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 门店编码，唯一 */
    private String code;

    private String name;

    private String address;

    private String phone;

    /** 开门时间。MyBatis-Plus 3.5.x 原生支持 LocalTime */
    private LocalTime openTime;

    /** 关门时间 */
    private LocalTime closeTime;

    /** 状态：0 已停业 / 1 营业中（见 StoreStatus） */
    private Integer status;

    /** 乐观锁版本号，防止并发更新互相覆盖 */
    @Version
    private Integer version;

    /** 逻辑删除标记，MyBatis-Plus 自动附加 deleted = 0 条件 */
    @TableLogic
    private Integer deleted;

    /** 创建时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间，插入与更新时自动填充 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    // ==================== getter / setter ====================
    // PO 是「贫血」数据结构，用 setter 是刻意的 —— 它没有业务行为，
    // 只是表的一行快照，加 final/setter 限制反而碍事。

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public void setOpenTime(LocalTime openTime) {
        this.openTime = openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(LocalTime closeTime) {
        this.closeTime = closeTime;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
