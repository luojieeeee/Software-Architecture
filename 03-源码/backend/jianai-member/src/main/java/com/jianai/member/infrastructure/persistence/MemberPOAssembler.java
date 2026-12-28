package com.jianai.member.infrastructure.persistence;

import com.jianai.common.domain.Money;
import com.jianai.member.domain.BalanceLog;
import com.jianai.member.domain.BalanceLogType;
import com.jianai.member.domain.Member;
import com.jianai.member.domain.MemberLevel;
import com.jianai.member.domain.MemberStatus;
import com.jianai.member.domain.PointLog;
import com.jianai.member.domain.PointLogType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Member ⇄ PO 转换器。
 *
 * <p>Money ⇄ BigDecimal 的转换只发生在本类（基础设施边界）：
 * 领域层只见 Money（类型级非负 + 2 位小数），数据库只见 DECIMAL。
 */
@Component
public class MemberPOAssembler {

    public Member toDomain(MemberPO po) {
        if (po == null) {
            return null;
        }
        return Member.restore(
                po.getId(),
                po.getMemberNo(),
                po.getPhoneMasked(),
                po.getPhoneHash(),
                MemberLevel.fromCode(po.getLevel()),
                toMoney(po.getBalance()),
                po.getPoints() == null ? 0 : po.getPoints(),
                toMoney(po.getTotalSpend()),
                MemberStatus.fromCode(po.getStatus()),
                po.getVersion() == null ? 0 : po.getVersion(),
                po.getCreatedAt(),
                po.getUpdatedAt());
    }

    /** 领域对象 → 新 PO（不含 id/version/审计字段） */
    public MemberPO toNewPO(Member member) {
        MemberPO po = new MemberPO();
        po.setMemberNo(member.getMemberNo());
        po.setPhoneMasked(member.getPhoneMasked());
        po.setPhoneHash(member.getPhoneHash());
        po.setLevel(member.getAccount().getLevel().getCode());
        po.setBalance(member.getAccount().getBalance().amount());
        po.setPoints(member.getAccount().getPoints());
        po.setTotalSpend(member.getAccount().getTotalSpend().amount());
        po.setStatus(member.getAccount().getStatus().getCode());
        return po;
    }

    // ==================== 流水转换 ====================

    public BalanceLogPO toNewPO(BalanceLog log) {
        BalanceLogPO po = new BalanceLogPO();
        po.setMemberId(log.getMemberId());
        po.setBizType(log.getBizType().getCode());
        po.setAmount(log.getAmount().amount());
        po.setBalanceAfter(log.getBalanceAfter().amount());
        po.setBizNo(log.getBizNo());
        return po;
    }

    public BalanceLog toDomain(BalanceLogPO po) {
        if (po == null) {
            return null;
        }
        BalanceLogType type = BalanceLogType.fromCode(po.getBizType());
        return BalanceLog.restore(
                po.getId(),
                po.getMemberId(),
                type == null ? BalanceLogType.RECHARGE : type,
                toMoney(po.getAmount()),
                toMoney(po.getBalanceAfter()),
                po.getBizNo(),
                po.getCreatedAt());
    }

    public PointLogPO toNewPO(PointLog log) {
        PointLogPO po = new PointLogPO();
        po.setMemberId(log.getMemberId());
        po.setBizType(log.getBizType().getCode());
        po.setPoints(log.getPoints());
        po.setPointsAfter(log.getPointsAfter());
        po.setBizNo(log.getBizNo());
        return po;
    }

    public PointLog toDomain(PointLogPO po) {
        if (po == null) {
            return null;
        }
        PointLogType type = PointLogType.fromCode(po.getBizType());
        return PointLog.restore(
                po.getId(),
                po.getMemberId(),
                type == null ? PointLogType.EARN : type,
                po.getPoints() == null ? 0 : po.getPoints(),
                po.getPointsAfter() == null ? 0 : po.getPointsAfter(),
                po.getBizNo(),
                po.getCreatedAt());
    }

    private static Money toMoney(BigDecimal value) {
        return value == null ? Money.zero() : new Money(value);
    }
}
