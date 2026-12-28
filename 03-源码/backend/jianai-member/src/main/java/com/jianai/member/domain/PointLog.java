package com.jianai.member.domain;

import java.time.LocalDateTime;

/**
 * 积分流水（t_mbr_point_log 实体，只增不改）。
 *
 * <p>与 {@link BalanceLog} 同构：由聚合根在积分变动时创建，
 * 保证「每次积分变动都有流水」。
 */
public class PointLog {

    private Long id;

    private Long memberId;

    private PointLogType bizType;

    /** 变动积分数（正数；方向由 bizType 表达） */
    private int points;

    /** 本笔变动后的积分快照 */
    private int pointsAfter;

    /** 业务单号 / 原因 */
    private String bizNo;

    private LocalDateTime createdAt;

    private PointLog() {
    }

    /** 由聚合根在积分变动时调用（包级可见，禁止应用层直接 new） */
    public static PointLog record(Long memberId, PointLogType bizType, int points,
                           int pointsAfter, String bizNo) {
        PointLog log = new PointLog();
        log.memberId = memberId;
        log.bizType = bizType;
        log.points = points;
        log.pointsAfter = pointsAfter;
        log.bizNo = bizNo;
        return log;
    }

    /** 从持久化状态还原（供基础设施层装配） */
    public static PointLog restore(Long id, Long memberId, PointLogType bizType,
                                    int points, int pointsAfter, String bizNo,
                                    LocalDateTime createdAt) {
        PointLog log = new PointLog();
        log.id = id;
        log.memberId = memberId;
        log.bizType = bizType;
        log.points = points;
        log.pointsAfter = pointsAfter;
        log.bizNo = bizNo;
        log.createdAt = createdAt;
        return log;
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public PointLogType getBizType() {
        return bizType;
    }

    public int getPoints() {
        return points;
    }

    public int getPointsAfter() {
        return pointsAfter;
    }

    public String getBizNo() {
        return bizNo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void assignId(Long id) {
        this.id = id;
    }
}
