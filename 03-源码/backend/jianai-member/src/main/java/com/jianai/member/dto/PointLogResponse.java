package com.jianai.member.dto;

import com.jianai.member.domain.PointLog;

/**
 * 积分流水响应。
 */
public class PointLogResponse {

    private Long id;

    /** 类型码：1 消费赠送 / 2 积分扣减 */
    private int bizType;

    private String bizTypeLabel;

    /** 变动积分数 */
    private int points;

    /** 本笔后积分快照 */
    private int pointsAfter;

    /** 业务单号 / 原因 */
    private String bizNo;

    private String createdAt;

    public static PointLogResponse from(PointLog log) {
        PointLogResponse r = new PointLogResponse();
        r.id = log.getId();
        r.bizType = log.getBizType().getCode();
        r.bizTypeLabel = log.getBizType().getLabel();
        r.points = log.getPoints();
        r.pointsAfter = log.getPointsAfter();
        r.bizNo = log.getBizNo();
        r.createdAt = log.getCreatedAt() == null ? null : log.getCreatedAt().toString();
        return r;
    }

    public Long getId() {
        return id;
    }

    public int getBizType() {
        return bizType;
    }

    public String getBizTypeLabel() {
        return bizTypeLabel;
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

    public String getCreatedAt() {
        return createdAt;
    }
}
