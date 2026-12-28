package com.jianai.member.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员持久化对象。对应数据字典表 {@code t_mbr_member}（V11 迁移）。
 *
 * <p>关键索引（DDL 中定义，此处为说明）：
 * <ul>
 *   <li>{@code uk_member_no (member_no)} —— 会员编号唯一</li>
 *   <li>{@code uk_phone_hash (phone_hash)} —— 手机号哈希唯一（不明文存储，合规 §1.5）</li>
 *   <li>{@code idx_member_level_status (level, status)} —— 管理端按等级/状态筛选</li>
 * </ul>
 *
 * <p><b>balance 用 BigDecimal 而非 Money：</b>PO 是持久化形态，
 * 与数据库 DECIMAL(12,2) 精确对应；Money 的不变式校验属于领域层职责，
 * 由 Assembler 在边界转换。反向把领域类型泄漏到基础设施会拖累 MyBatis
 * （需要为 Money 注册 TypeHandler，得不偿失）。
 */
@TableName("v_mbr_member_account")
public class MemberPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会员编号，形如 M20261024-0007 */
    private String memberNo;

    /** 脱敏手机号 138****8888 */
    private String phoneMasked;

    /** 手机号 SHA-256 十六进制 */
    private String phoneHash;

    /** 等级码：0 普通 / 1 银卡 / 2 金卡 / 3 钻石 */
    private Integer level;

    /** 储值余额（元） */
    private BigDecimal balance;

    /** 积分 */
    private Integer points;

    /** 累计消费（元） */
    private BigDecimal totalSpend;

    /** 状态码：1 正常 / 0 冻结 */
    private Integer status;

    private Integer version;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMemberNo() {
        return memberNo;
    }

    public void setMemberNo(String memberNo) {
        this.memberNo = memberNo;
    }

    public String getPhoneMasked() {
        return phoneMasked;
    }

    public void setPhoneMasked(String phoneMasked) {
        this.phoneMasked = phoneMasked;
    }

    public String getPhoneHash() {
        return phoneHash;
    }

    public void setPhoneHash(String phoneHash) {
        this.phoneHash = phoneHash;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }

    public BigDecimal getTotalSpend() {
        return totalSpend;
    }

    public void setTotalSpend(BigDecimal totalSpend) {
        this.totalSpend = totalSpend;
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
