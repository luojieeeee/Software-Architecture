package com.jianai.member.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 积分流水持久化对象（t_mbr_point_log，只增不改）。
 *
 * <p>字段 {@code points_after} 是「本笔后积分快照」——数据字典中曾写作
 * balance_after，那对积分表是笔误，随实现以 points_after 为准（文档已同步）。
 */
@TableName("t_mbr_point_log")
public class PointLogPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long memberId;

    /** 类型码：1 消费赠送 / 2 积分扣减 */
    private Integer bizType;

    /** 变动积分数 */
    private Integer points;

    /** 本笔后积分快照 */
    private Integer pointsAfter;

    /** 业务单号 / 原因 */
    private String bizNo;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Integer getBizType() {
        return bizType;
    }

    public void setBizType(Integer bizType) {
        this.bizType = bizType;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }

    public Integer getPointsAfter() {
        return pointsAfter;
    }

    public void setPointsAfter(Integer pointsAfter) {
        this.pointsAfter = pointsAfter;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
