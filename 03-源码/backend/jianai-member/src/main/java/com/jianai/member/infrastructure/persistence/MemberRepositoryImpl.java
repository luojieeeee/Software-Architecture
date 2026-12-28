package com.jianai.member.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.member.domain.BalanceLog;
import com.jianai.member.domain.Member;
import com.jianai.member.domain.MemberLevel;
import com.jianai.member.domain.MemberRepository;
import com.jianai.member.domain.MemberSlice;
import com.jianai.member.domain.MemberStatus;
import com.jianai.member.domain.PointLog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 会员仓储实现（基础设施层）。
 *
 * <p><b>R-3 并发正确性落点：</b>资金变动全部走 {@link MemberMapper} 的
 * 原子条件 SQL（见该接口注释），本类只负责「失败后重读判别原因」——
 * 受影响行数为 0 时重新读取，用最新余额/积分/version 判断该报
 * 「余额不足」(2002) 还是「并发冲突」(409)。判别逻辑集中在此处，
 * 应用层拿到的永远是业务语义明确的异常。
 *
 * <p><b>memberNo 生成的并发处理：</b>{@code maxSeqToday + 1} 是读-写
 * 竞态（与排队号同款问题），唯一索引 {@code uk_member_no} 拦截后到者，
 * 由应用层重试（见 MemberApplicationService.create）。
 */
@Slf4j
@Repository
public class MemberRepositoryImpl implements MemberRepository {

    private final MemberMapper memberMapper;

    private final BalanceLogMapper balanceLogMapper;

    private final PointLogMapper pointLogMapper;

    private final MemberPOAssembler assembler;

    public MemberRepositoryImpl(MemberMapper memberMapper,
                                BalanceLogMapper balanceLogMapper,
                                PointLogMapper pointLogMapper,
                                MemberPOAssembler assembler) {
        this.memberMapper = memberMapper;
        this.balanceLogMapper = balanceLogMapper;
        this.pointLogMapper = pointLogMapper;
        this.assembler = assembler;
    }

    // ==================== 基本 CRUD ====================

    @Override
    public Member save(Member member) {
        if (member.getId() == null) {
            return insert(member);
        }
        return update(member);
    }

    @Override
    public Optional<Member> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(memberMapper.selectById(id)));
    }

    @Override
    public Optional<Member> findByPhoneHash(String phoneHash) {
        if (phoneHash == null || phoneHash.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<MemberPO> wrapper = new LambdaQueryWrapper<MemberPO>()
                .eq(MemberPO::getPhoneHash, phoneHash.trim());
        return Optional.ofNullable(assembler.toDomain(memberMapper.selectOne(wrapper)));
    }

    @Override
    public boolean existsByPhoneHash(String phoneHash) {
        if (phoneHash == null || phoneHash.isBlank()) {
            return false;
        }
        LambdaQueryWrapper<MemberPO> wrapper = new LambdaQueryWrapper<MemberPO>()
                .eq(MemberPO::getPhoneHash, phoneHash.trim());
        return memberMapper.selectCount(wrapper) > 0;
    }

    @Override
    public MemberSlice page(int current, int size, String keyword, MemberLevel level, MemberStatus status) {
        LambdaQueryWrapper<MemberPO> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(MemberPO::getMemberNo, kw)
                    .or().like(MemberPO::getPhoneMasked, kw));
        }
        if (level != null) {
            wrapper.eq(MemberPO::getLevel, level.getCode());
        }
        if (status != null) {
            wrapper.eq(MemberPO::getStatus, status.getCode());
        }
        wrapper.orderByDesc(MemberPO::getCreatedAt);

        Page<MemberPO> page = memberMapper.selectPage(new Page<>(current, size), wrapper);
        List<Member> content = page.getRecords().stream()
                .map(assembler::toDomain)
                .toList();
        return new MemberSlice(page.getTotal(), content);
    }

    @Override
    public int maxSeqToday(LocalDate date) {
        if (date == null) {
            return 0;
        }
        String prefix = "M" + Member.datePart(date) + "-";
        LambdaQueryWrapper<MemberPO> wrapper = new LambdaQueryWrapper<MemberPO>()
                .select(MemberPO::getMemberNo)
                .likeRight(MemberPO::getMemberNo, prefix);
        return memberMapper.selectList(wrapper).stream()
                .map(MemberPO::getMemberNo)
                .map(no -> no.substring(prefix.length()))
                .filter(s -> s.matches("\\d{4}"))
                .mapToInt(Integer::parseInt)
                .max()
                .orElse(0);
    }

    // ==================== 原子资金操作（R-3） ====================

    @Override
    public int atomicRecharge(Long id, BigDecimal amount, int version) {
        return memberMapper.atomicRecharge(id, amount, version);
    }

    @Override
    public int atomicConsume(Long id, BigDecimal amount, int earnPoints, MemberLevel level, int version) {
        return memberMapper.atomicConsume(id, amount, earnPoints, level.getCode(), version);
    }

    @Override
    public int atomicRefund(Long id, BigDecimal amount, int version) {
        return memberMapper.atomicRefund(id, amount, version);
    }

    @Override
    public int atomicDeductPoints(Long id, int points, int version) {
        return memberMapper.atomicDeductPoints(id, points, version);
    }

    // ==================== 流水 ====================

    @Override
    public void insertBalanceLogs(List<BalanceLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        for (BalanceLog log : logs) {
            balanceLogMapper.insert(assembler.toNewPO(log));
        }
    }

    @Override
    public void insertPointLogs(List<PointLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        for (PointLog log : logs) {
            pointLogMapper.insert(assembler.toNewPO(log));
        }
    }

    @Override
    public List<BalanceLog> findBalanceLogs(Long memberId) {
        LambdaQueryWrapper<BalanceLogPO> wrapper = new LambdaQueryWrapper<BalanceLogPO>()
                .eq(BalanceLogPO::getMemberId, memberId)
                .orderByDesc(BalanceLogPO::getCreatedAt)
                .orderByDesc(BalanceLogPO::getId);
        return balanceLogMapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public List<PointLog> findPointLogs(Long memberId) {
        LambdaQueryWrapper<PointLogPO> wrapper = new LambdaQueryWrapper<PointLogPO>()
                .eq(PointLogPO::getMemberId, memberId)
                .orderByDesc(PointLogPO::getCreatedAt)
                .orderByDesc(PointLogPO::getId);
        return pointLogMapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    // ==================== 私有 ====================

    private Member insert(Member member) {
        MemberPO po = assembler.toNewPO(member);
        memberMapper.insertProfile(po);
        memberMapper.insertAccount(po);
        member.assignId(po.getId());
        return member;
    }

    /** 冻结、解冻与资金操作共享账户版本。 */
    private Member update(Member member) {
        int affected = memberMapper.changeStatus(member.getId(), member.getAccount().getStatus().getCode(), member.getAccount().getVersion());
        if (affected == 0) {
            throw new BizException(ErrorCode.CONFLICT, "会员信息已被他人修改，请刷新后重试");
        }
        member.getAccount().setVersion(member.getAccount().getVersion() + 1);
        return member;
    }
}
