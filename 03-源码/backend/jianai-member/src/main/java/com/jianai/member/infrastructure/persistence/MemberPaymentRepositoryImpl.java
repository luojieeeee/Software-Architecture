package com.jianai.member.infrastructure.persistence;

import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.member.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class MemberPaymentRepositoryImpl implements MemberPaymentRepository {
    private final MemberPaymentMapper mapper;

    public void lockAccount(Long id) {
        if (mapper.lockAccount(id) == null) throw new BizException(ErrorCode.MEMBER_NOT_FOUND);
    }
    public MemberCard findCard(Long id) { return mapper.findCard(id); }
    public void openCard(Long id, String bizNo) { mapper.openCard(id, bizNo); }
    public BigDecimal findRecharge(Long id, String bizNo) { return mapper.findRecharge(id, bizNo); }
    public void recordRecharge(Long id, String bizNo, BigDecimal amount) { mapper.recordRecharge(id, bizNo, amount); }
    public MemberConsumption findConsumption(String paymentNo) { return mapper.findConsumption(paymentNo); }
    public void insertConsumption(MemberConsumption consumption) { mapper.insertConsumption(consumption); }
    public void markRefunded(String paymentNo) { mapper.markRefunded(paymentNo); }
    public List<MemberConsumption> findConsumptions(Long id) { return mapper.findConsumptions(id); }
    public int settleAccount(Long id, BigDecimal amount, BigDecimal debit, int points, int level) {
        return mapper.settleAccount(id, amount, debit, points, level);
    }
    public int refundAccount(Long id, BigDecimal amount, BigDecimal credit, int points) {
        return mapper.refundAccount(id, amount, credit, points);
    }
}
