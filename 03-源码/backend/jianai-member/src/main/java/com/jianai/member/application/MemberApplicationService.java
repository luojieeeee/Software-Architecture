package com.jianai.member.application;

import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.PageResult;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.member.domain.BalanceLog;
import com.jianai.member.domain.Member;
import com.jianai.member.domain.MemberLevel;
import com.jianai.member.domain.MemberRepository;
import com.jianai.member.domain.MemberSlice;
import com.jianai.member.domain.MemberStatus;
import com.jianai.member.domain.PointLog;
import com.jianai.member.dto.BalanceLogResponse;
import com.jianai.member.dto.ConsumeRequest;
import com.jianai.member.dto.CreateMemberRequest;
import com.jianai.member.dto.MemberPageQuery;
import com.jianai.member.dto.MemberResponse;
import com.jianai.member.dto.PointLogResponse;
import com.jianai.member.dto.RechargeRequest;
import com.jianai.member.dto.RefundRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * 会员应用服务 —— FR-10/11/12 用例编排 + <b>C1（数据级 RBAC）</b> +
 * <b>R-3（储值并发扣减）</b>两个复杂度场景的落点。
 *
 * <p><b>数据级过滤（RBAC 第 ③ 层）：</b>会员是全局实体（无门店维度），
 * 规则比预约/排队简单——顾客只能看/操作自己的卡；管理员与店长全域。
 * 判断依据来自签名 JWT 的 memberId，前端传任何 id 都绕不过。
 *
 * <p><b>资金操作的并发模型（R-3）：</b>
 * <pre>
 *   ① 领域方法（内存）：状态/余额/积分校验 + 生成流水 —— 便宜、友好失败
 *   ② 原子 SQL（数据库）：balance = balance - ? WHERE balance >= ?
 *      —— 绝对正确，并发下由数据库串行裁决
 *   ③ 失败判别：affected = 0 时重读，区分「余额不足」(2002)
 *      与「version 冲突」(409)，给调用方明确的业务语义
 *   ④ 流水与资金变动同事务（@Transactional）—— 不会出现
 *      「钱变了账没记」的中间态
 *   ⑤ <b>version 冲突必须重试</b>（见 {@link #withConflictRetry}）：
 *      不重试的话，10 个并发扣减里只有 1 个成功、其余全是 409，
 *      正确性没问题但可用性为零
 * </pre>
 *
 * <p><b>为什么资金方法必须 isolation = READ_COMMITTED：</b>
 * 重试的前提是「重读能拿到别人已提交的新 version」。MySQL 默认
 * REPEATABLE READ 下，同一事务内第二次 SELECT 走的是首次建立的快照，
 * 重读会一直拿到<b>旧 version</b>，重试多少次都是白费。这条与
 * queue 取号（V9 修复）是同一个坑。
 *
 * <p><b>为什么流水驱动原子 SQL 的参数：</b>领域方法生成的流水就是
 * 「这笔业务到底改了什么」的唯一事实来源——充值可能含赠款（两笔流水），
 * 消费可能赠积分（两类流水）。从流水汇总出的增量去执行原子 SQL，
 * 避免在应用层重复业务规则（赠款档位、返分比例）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberApplicationService {

    /** 会员编号生成最大重试次数（撞 uk_member_no 时换下一个序号） */
    private static final int MAX_MEMBER_NO_ATTEMPTS = 3;

    /**
     * 资金操作 version 冲突的最大重试次数。
     *
     * <p>取 5 与 queue 取号一致：实测 10 并发下 5 次重试可全部落库；
     * 再多只会把锁等待转嫁成线程堆积。
     */
    private static final int MAX_CONFLICT_RETRIES = 5;

    private final MemberRepository memberRepository;
    private final com.jianai.member.domain.MemberPaymentRepository memberPayments;

    private MemberResponse response(Member member) {
        MemberResponse result = MemberResponse.from(member);
        boolean superMember = memberPayments.findCard(member.getId()) != null;
        result.setMembershipType(superMember ? 1 : 0);
        result.setMembershipLabel(superMember ? "超级会员" : "普通会员");
        result.setDiscountRate(superMember ? new BigDecimal("0.88") : BigDecimal.ONE);
        return result;
    }

    @Transactional(readOnly = true)
    public java.util.List<com.jianai.member.domain.MemberConsumption> getConsumptions(Long id) {
        assertCanAccess(findOrThrow(id));
        return memberPayments.findConsumptions(id);
    }

    // ==================== 建档（FR-10） ====================

    /**
     * 为顾客开设会员（管理员/店长操作，perm: member:create）。
     *
     * <p>手机号哈希查重：{@code uk_phone_hash} 唯一，重复建档返回
     * 「该手机号已注册」(2003)。memberNo 撞号时自动换号重试。
     */
    @Transactional
    public MemberResponse create(CreateMemberRequest request) {
        String phone = request.getPhone();
        for (int attempt = 1; attempt <= MAX_MEMBER_NO_ATTEMPTS; attempt++) {
            String memberNo = nextMemberNo();
            Member member = Member.create(memberNo, phone);
            try {
                Member saved = memberRepository.save(member);
                log.info("会员建档成功 memberNo={} phoneMasked={}",
                        saved.getMemberNo(), saved.getPhoneMasked());
                return response(saved);
            } catch (DuplicateKeyException e) {
                if (memberRepository.existsByPhoneHash(member.getPhoneHash())) {
                    throw new BizException(ErrorCode.MEMBER_ACCOUNT_EXISTS);
                }
                log.warn("会员编号冲突（并发建档），第 {}/{} 次重试 memberNo={}",
                        attempt, MAX_MEMBER_NO_ATTEMPTS, memberNo);
            }
        }
        throw new BizException(ErrorCode.CONFLICT, "当前建档人数较多，请稍后重试");
    }

    // ==================== 查询 ====================

    /** 会员详情（perm: member:read；顾客仅限本人） */
    @Transactional(readOnly = true)
    public MemberResponse getById(Long id) {
        Member member = findOrThrow(id);
        assertCanAccess(member);
        return response(member);
    }

    /** 当前登录顾客的会员卡（从 JWT memberId 派生，防越权看他人） */
    @Transactional(readOnly = true)
    public MemberResponse getMe() {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.memberId() == null) {
            throw new BizException(ErrorCode.MEMBER_NOT_FOUND, "当前账号未绑定会员");
        }
        return getById(current.memberId());
    }

    /** 管理端会员分页（perm: member:read） */
    @Transactional(readOnly = true)
    public PageResult<MemberResponse> page(MemberPageQuery query) {
        MemberLevel level = query.getLevel() == null ? null : MemberLevel.fromCode(query.getLevel());
        MemberStatus status = query.getStatus() == null ? null : MemberStatus.fromCode(query.getStatus());
        MemberSlice slice = memberRepository.page(
                (int) query.getCurrent(), (int) query.getSize(),
                query.getKeyword(), level, status);
        List<MemberResponse> records = slice.content().stream()
                .map(this::response)
                .toList();
        return PageResult.of(slice.total(), query.getCurrent(), query.getSize(), records);
    }

    /** 储值流水（对账；perm: member:read；顾客仅限本人） */
    @Transactional(readOnly = true)
    public List<BalanceLogResponse> getBalanceLogs(Long id) {
        Member member = findOrThrow(id);
        assertCanAccess(member);
        return memberRepository.findBalanceLogs(id).stream()
                .map(BalanceLogResponse::from)
                .toList();
    }

    /** 积分流水（perm: member:read；顾客仅限本人） */
    @Transactional(readOnly = true)
    public List<PointLogResponse> getPointLogs(Long id) {
        Member member = findOrThrow(id);
        assertCanAccess(member);
        return memberRepository.findPointLogs(id).stream()
                .map(PointLogResponse::from)
                .toList();
    }

    // ==================== 储值（FR-11） ====================

    /**
     * 充值（perm: member:recharge；顾客可给自己充，管理员/店长代充）。
     *
     * <p>赠款由服务端按档位计算（{@link MemberAccountRules#giftFor}），
     * 记 RECHARGE + GIFT 两笔流水。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MemberResponse recharge(Long id, RechargeRequest request) {
        Money amount = new Money(request.getAmount());
        Member current = findOrThrow(id);
        assertCanAccess(current);
        memberPayments.lockAccount(id);
        BigDecimal existing = memberPayments.findRecharge(id, request.getBizNo());
        if (existing != null) {
            if (existing.compareTo(amount.amount()) != 0) {
                throw new BizException(ErrorCode.CONFLICT, "相同充值单号的金额不一致");
            }
            return response(findOrThrow(id));
        }
        return withConflictRetry("充值", () -> {
            Member member = findOrThrow(id);
            assertCanAccess(member);
            if (!member.getAccount().getStatus().isActive()) {
                throw new BizException(ErrorCode.MEMBER_FROZEN);
            }

            List<BalanceLog> logs = MemberAccountRules.recharge(member.getAccount(), amount, request.getBizNo());

            // 流水即事实来源：RECHARGE + GIFT 两笔的合计就是本次入账总额
            BigDecimal totalCredit = logs.stream()
                    .map(l -> l.getAmount().amount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int affected = memberRepository.atomicRecharge(id, totalCredit, member.getAccount().getVersion());
            if (affected == 0) {
                throw new VersionConflict();
            }
            member.getAccount().setVersion(member.getAccount().getVersion() + 1);
            memberRepository.insertBalanceLogs(logs);
            memberPayments.recordRecharge(id, request.getBizNo(), amount.amount());
            memberPayments.openCard(id, request.getBizNo());

            log.info("会员充值成功 memberId={} 实付={} 赠送后入账={} bizNo={}",
                    id, amount.toPlainString(), totalCredit.toPlainString(), request.getBizNo());
            return response(member);
        });
    }

    /**
     * 储值消费扣减（perm: member:consume，仅管理员/店长——支付场景前置能力）。
     *
     * <p>R-3 并发验证入口：N 个并发扣减同一会员，数据库
     * {@code WHERE balance >= ?} 保证不透支，余额不足者得 2002，
     * 最终余额与流水合计严格一致。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MemberResponse consume(Long id, ConsumeRequest request) {
        Money amount = new Money(request.getAmount());
        return withConflictRetry("消费扣减", () -> {
            Member member = findOrThrow(id);
            assertStaffOnly();
            if (!member.getAccount().getStatus().isActive()) {
                throw new BizException(ErrorCode.MEMBER_FROZEN);
            }

            MemberAccountRules.Consumption change;
            try {
                change = MemberAccountRules.consume(member.getAccount(), amount, request.getBizNo());
            } catch (IllegalStateException e) {
                // 领域层余额/状态校验失败（内存预检，友好失败）
                throw new BizException(ErrorCode.MEMBER_BALANCE_NOT_ENOUGH);
            }
            List<BalanceLog> balanceLogs = change.balanceLogs();
            List<PointLog> pointLogs = change.pointLogs();
            BigDecimal debit = balanceLogs.stream()
                    .map(l -> l.getAmount().amount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            int earnedPoints = pointLogs.stream().mapToInt(PointLog::getPoints).sum();

            int affected = memberRepository.atomicConsume(id, debit, earnedPoints, member.getAccount().getLevel(), member.getAccount().getVersion());
            if (affected == 0) {
                // 0 行有两种可能：余额被别人扣光（真失败，不重试）
                // 或只是 version 被别人推进（可重试）——必须区分，
                // 否则余额不足也会被白重试 5 次
                Member fresh = findOrThrow(id);
                if (!fresh.getAccount().getBalance().isGreaterThanOrEqual(amount)) {
                    throw new BizException(ErrorCode.MEMBER_BALANCE_NOT_ENOUGH);
                }
                throw new VersionConflict();
            }
            member.getAccount().setVersion(member.getAccount().getVersion() + 1);
            memberRepository.insertBalanceLogs(balanceLogs);
            memberRepository.insertPointLogs(pointLogs);

            log.info("会员消费扣减成功 memberId={} amount={} 获积分={} bizNo={}",
                    id, amount.toPlainString(), earnedPoints, request.getBizNo());
            return response(member);
        });
    }

    /**
     * 退费（perm: member:refund，仅管理员/店长）。
     *
     * <p>累计消费同步回退（防退费穿底由 SQL 条件保证）；
     * 等级只升不降，不受退费影响。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MemberResponse refund(Long id, RefundRequest request) {
        Money amount = new Money(request.getAmount());
        return withConflictRetry("退费", () -> {
            Member member = findOrThrow(id);
            assertStaffOnly();
            if (!member.getAccount().getStatus().isActive()) {
                throw new BizException(ErrorCode.MEMBER_FROZEN);
            }

            List<BalanceLog> logs;
            try {
                logs = MemberAccountRules.refund(member.getAccount(), amount, request.getBizNo());
            } catch (IllegalStateException e) {
                // 超出累计消费：真业务失败（领域不变式），不重试
                throw new BizException(ErrorCode.MEMBER_REFUND_EXCEEDED);
            }
            BigDecimal credit = logs.stream()
                    .map(l -> l.getAmount().amount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int affected = memberRepository.atomicRefund(id, credit, member.getAccount().getVersion());
            if (affected == 0) {
                throw new VersionConflict();
            }
            member.getAccount().setVersion(member.getAccount().getVersion() + 1);
            memberRepository.insertBalanceLogs(logs);

            log.info("会员退费成功 memberId={} amount={} bizNo={}",
                    id, amount.toPlainString(), request.getBizNo());
            return response(member);
        });
    }

    // ==================== 积分（FR-12） ====================

    /** 积分扣减（perm: member:points，仅管理员/店长——兑换/冲正） */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MemberResponse deductPoints(Long id, com.jianai.member.dto.PointsDeductRequest request) {
        return withConflictRetry("积分扣减", () -> {
            Member member = findOrThrow(id);
            assertStaffOnly();
            if (!member.getAccount().getStatus().isActive()) {
                throw new BizException(ErrorCode.MEMBER_FROZEN);
            }

            List<PointLog> logs;
            try {
                logs = MemberAccountRules.deductPoints(member.getAccount(), request.getPoints(), request.getBizNo());
            } catch (IllegalStateException e) {
                throw new BizException(ErrorCode.CONFLICT, "积分不足，无法扣减");
            }
            int debit = logs.stream().mapToInt(PointLog::getPoints).sum();

            int affected = memberRepository.atomicDeductPoints(id, debit, member.getAccount().getVersion());
            if (affected == 0) {
                throw new VersionConflict();
            }
            member.getAccount().setVersion(member.getAccount().getVersion() + 1);
            memberRepository.insertPointLogs(logs);

            log.info("会员积分扣减成功 memberId={} points={} bizNo={}",
                    id, debit, request.getBizNo());
            return response(member);
        });
    }

    // ==================== 冻结 / 解冻 ====================

    /** 冻结会员（风控 / 纠纷处理中；perm: member:manage） */
    @Transactional
    public MemberResponse freeze(Long id) {
        Member member = findOrThrow(id);
        assertStaffOnly();
        member.getAccount().setStatus(MemberStatus.FROZEN);
        Member saved = memberRepository.save(member);
        log.info("会员已冻结 memberId={} memberNo={}", id, saved.getMemberNo());
        return response(saved);
    }

    /** 解冻会员（perm: member:manage） */
    @Transactional
    public MemberResponse unfreeze(Long id) {
        Member member = findOrThrow(id);
        assertStaffOnly();
        member.getAccount().setStatus(MemberStatus.ACTIVE);
        Member saved = memberRepository.save(member);
        log.info("会员已解冻 memberId={} memberNo={}", id, saved.getMemberNo());
        return response(saved);
    }

    // ==================== 并发重试（R-3 可用性） ====================

    /**
     * 「读 → 改 → 原子写」的重试模板。
     *
     * <p>资金操作在高并发下命中 version 冲突（{@code affected = 0}）是
     * <b>正常现象</b>而非错误——数据库的乐观锁本来就是靠它串行裁决的。
     * 直接把冲突抛给调用方，等于把可用性问题转嫁给用户：实测 10 并发
     * 扣减同一会员，不重试时只有 2 次成功、8 次 409。
     *
     * <p><b>只对 version 冲突重试</b>：余额不足、积分不足、退费超累计消费
     * 都是业务不变式失败，重试一万次也是同样结果，因此那些分支抛
     * {@link BizException} 而非 {@link VersionConflict}，不会被本模板捕获。
     *
     * <p><b>退避带抖动</b>：固定间隔会让重试线程再次同时到达，形成
     * 二次冲突（惊群）；抖动把重试打散。
     */
    private MemberResponse withConflictRetry(String op, Supplier<MemberResponse> attempt) {
        for (int i = 1; i <= MAX_CONFLICT_RETRIES; i++) {
            try {
                return attempt.get();
            } catch (VersionConflict e) {
                if (i == MAX_CONFLICT_RETRIES) {
                    log.warn("{} version 冲突已重试 {} 次仍失败，放弃", op, MAX_CONFLICT_RETRIES);
                    throw concurrentConflict();
                }
                log.debug("{} 命中 version 冲突，第 {}/{} 次重试", op, i, MAX_CONFLICT_RETRIES);
                backoff(i);
            }
        }
        throw concurrentConflict();
    }

    /** 冲突退避：10ms × 尝试次数 + 0~20ms 抖动 */
    private void backoff(int attempt) {
        try {
            Thread.sleep(10L * attempt + ThreadLocalRandom.current().nextInt(20));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 内部信号：原子更新 0 行且已排除业务失败 ⇒ 纯 version 冲突，可重试 */
    private static final class VersionConflict extends RuntimeException {
        VersionConflict() {
            super("version conflict", null, false, false);
        }
    }

    // ==================== 私有 ====================

    private Member findOrThrow(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.MEMBER_NOT_FOUND));
    }

    /**
     * 断言当前登录人可访问指定会员（RBAC 第 ③ 层）。
     *
     * <p>顾客仅限本人（JWT memberId 比对）；管理员/店长全域；
     * 技师在 MVP 中无会员数据访问需求，直接拒绝。
     */
    private void assertCanAccess(Member member) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin() || RoleCode.MANAGER.name().equals(current.role())) {
            return;
        }
        if (RoleCode.CUSTOMER.name().equals(current.role())) {
            if (!Objects.equals(current.memberId(), member.getId())) {
                log.warn("会员越权拦截：userId={} 尝试访问会员 {}", current.userId(), member.getId());
                throw new BizException(ErrorCode.FORBIDDEN, "无权访问其他会员的信息");
            }
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN, "无权访问会员信息");
    }

    /** 资金操作（扣减/退费/积分/冻结）仅管理员与店长可执行 */
    private void assertStaffOnly() {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin() || RoleCode.MANAGER.name().equals(current.role())) {
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN, "仅管理员或店长可执行该操作");
    }

    private BizException concurrentConflict() {
        return new BizException(ErrorCode.CONFLICT, "会员信息已被他人修改，请刷新后重试");
    }

    /**
     * 生成下一个会员编号：{@code M + yyyyMMdd + - + 4位序号}。
     *
     * <p>序号按日递增。{@code maxSeqToday + 1} 是读-写竞态，
     * 撞 {@code uk_member_no} 时由 {@link #create} 换号重试。
     */
    private String nextMemberNo() {
        LocalDate today = LocalDate.now();
        int seq = memberRepository.maxSeqToday(today) + 1;
        return "M" + Member.datePart(today) + "-" + String.format("%04d", seq);
    }
}
