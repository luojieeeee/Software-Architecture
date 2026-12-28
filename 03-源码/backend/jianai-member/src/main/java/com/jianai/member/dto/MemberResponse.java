package com.jianai.member.dto;

import com.jianai.member.domain.Member;

/**
 * 会员信息响应（对外不暴露 phone_hash）。
 */
public class MemberResponse {

    @lombok.Getter @lombok.Setter
    private int membershipType;
    @lombok.Getter @lombok.Setter
    private String membershipLabel = "普通会员";
    @lombok.Getter @lombok.Setter
    private java.math.BigDecimal discountRate = java.math.BigDecimal.ONE;

    private Long id;

    private String memberNo;

    /** 脱敏手机号 138****8888 */
    private String phoneMasked;

    /** 等级码 */
    private int level;

    /** 等级名称 */
    private String levelLabel;

    /** 储值余额（元） */
    private String balance;

    /** 积分 */
    private int points;

    /** 累计消费（元） */
    private String totalSpend;

    /** 状态码 */
    private int status;

    /** 状态名称 */
    private String statusLabel;

    private String createdAt;

    public static MemberResponse from(Member member) {
        MemberResponse r = new MemberResponse();
        r.id = member.getId();
        r.memberNo = member.getMemberNo();
        r.phoneMasked = member.getPhoneMasked();
        r.level = member.getAccount().getLevel().getCode();
        r.levelLabel = member.getAccount().getLevel().getLabel();
        r.balance = member.getAccount().getBalance().toPlainString();
        r.points = member.getAccount().getPoints();
        r.totalSpend = member.getAccount().getTotalSpend().toPlainString();
        r.status = member.getAccount().getStatus().getCode();
        r.statusLabel = member.getAccount().getStatus().getLabel();
        r.createdAt = member.getCreatedAt() == null ? null : member.getCreatedAt().toString();
        return r;
    }

    public Long getId() {
        return id;
    }

    public String getMemberNo() {
        return memberNo;
    }

    public String getPhoneMasked() {
        return phoneMasked;
    }

    public int getLevel() {
        return level;
    }

    public String getLevelLabel() {
        return levelLabel;
    }

    public String getBalance() {
        return balance;
    }

    public int getPoints() {
        return points;
    }

    public String getTotalSpend() {
        return totalSpend;
    }

    public int getStatus() {
        return status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
