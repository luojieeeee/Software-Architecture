package com.jianai.member.domain;

import com.jianai.common.domain.Money;

import java.time.LocalDateTime;

/** 储值、积分与冻结状态，对应 t_mbr_account。 */
public final class MemberAccount {
    private Long memberId;
    private MemberLevel level;
    private Money balance;
    private int points;
    private Money totalSpend;
    private MemberStatus status;
    private int version;
    private final LocalDateTime updatedAt;

    MemberAccount(Long memberId, MemberLevel level, Money balance, int points, Money totalSpend,
                  MemberStatus status, int version, LocalDateTime updatedAt) {
        this.memberId = memberId;
        this.level = level == null ? MemberLevel.NORMAL : level;
        this.balance = balance == null ? Money.zero() : balance;
        this.points = points;
        this.totalSpend = totalSpend == null ? Money.zero() : totalSpend;
        this.status = status == null ? MemberStatus.FROZEN : status;
        this.version = version;
        this.updatedAt = updatedAt;
    }

    void assignMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public MemberLevel getLevel() {
        return level;
    }

    public void setLevel(MemberLevel level) {
        this.level = level;
    }

    public Money getBalance() {
        return balance;
    }

    public void setBalance(Money balance) {
        this.balance = balance;
    }

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {
        this.points = points;
    }

    public Money getTotalSpend() {
        return totalSpend;
    }

    public void setTotalSpend(Money totalSpend) {
        this.totalSpend = totalSpend;
    }

    public MemberStatus getStatus() {
        return status;
    }

    public void setStatus(MemberStatus status) {
        this.status = status;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
