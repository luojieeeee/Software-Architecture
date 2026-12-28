package com.jianai.member.application;

import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.member.domain.BalanceLog;
import com.jianai.member.domain.Member;
import com.jianai.member.domain.MemberLevel;
import com.jianai.member.domain.MemberRepository;
import com.jianai.member.domain.MemberStatus;
import com.jianai.member.dto.ConsumeRequest;
import com.jianai.member.dto.CreateMemberRequest;
import com.jianai.member.dto.MemberResponse;
import com.jianai.member.dto.RechargeRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 会员应用服务测试 —— 覆盖 <b>R-3 并发失败判别</b>（原子更新 0 行时
 * 区分余额不足与 version 冲突）、<b>建档撞号重试</b>与
 * <b>数据级 RBAC</b>（顾客越权 / 店员专属操作）。
 *
 * <p>这三个逻辑都是「正确性关键但单测容易漏」的点：并发判别错会把
 * 「余额不足」误报成「冲突」或反之；RBAC 漏判即越权。
 */
class MemberApplicationServiceTest {

    private MemberRepository memberRepository;

    private MemberApplicationService service;
    private com.jianai.member.domain.MemberPaymentRepository memberPayments;

    @BeforeEach
    void setUp() {
        memberRepository = mock(MemberRepository.class);
        memberPayments = mock(com.jianai.member.domain.MemberPaymentRepository.class);
        service = new MemberApplicationService(memberRepository, memberPayments);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    // ==================== 建档 ====================

    @Test
    @DisplayName("会员编号撞唯一索引后自动换号重试，最终成功")
    void shouldRetryOnMemberNoCollision() {
        when(memberRepository.maxSeqToday(any())).thenReturn(6, 7);
        when(memberRepository.save(any()))
                .thenThrow(new DuplicateKeyException("dup uk_member_no"))
                .thenAnswer(inv -> {
                    Member m = inv.getArgument(0);
                    m.assignId(101L);
                    return m;
                });

        MemberResponse resp = service.create(request("13800000004"));

        assertEquals(101L, resp.getId());
        assertTrue(resp.getMemberNo().endsWith("-0008"), "重试应使用最新序号 7+1，实际: " + resp.getMemberNo());
        verify(memberRepository, times(2)).save(any());
    }

    @Test
    @DisplayName("手机号已注册 → 2003（DuplicateKey 后按 phone_hash 判别）")
    void shouldRejectDuplicatePhone() {
        when(memberRepository.maxSeqToday(any())).thenReturn(6);
        when(memberRepository.save(any()))
                .thenThrow(new DuplicateKeyException("dup uk_phone_hash"));
        when(memberRepository.existsByPhoneHash(any())).thenReturn(true);

        BizException ex = assertThrows(BizException.class,
                () -> service.create(request("13800000004")));

        assertEquals(2003, ex.getCode());
    }

    @Test
    @DisplayName("连续撞号达上限 → CONFLICT(409)")
    void shouldGiveUpAfterMaxAttempts() {
        when(memberRepository.maxSeqToday(any())).thenReturn(6);
        when(memberRepository.save(any())).thenThrow(new DuplicateKeyException("dup"));

        BizException ex = assertThrows(BizException.class,
                () -> service.create(request("13800000004")));

        assertEquals(409, ex.getCode());
        verify(memberRepository, times(3)).save(any());
    }

    // ==================== R-3：并发失败判别 ====================

    @Test
    @DisplayName("原子扣减 0 行且余额确已不足 → 2002（不是 409）")
    void shouldReportBalanceNotEnough() {
        Member poor = memberWithBalance("50");
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(poor));
        when(memberRepository.atomicConsume(eq(4L), any(), anyInt(), any(MemberLevel.class), anyInt())).thenReturn(0);
        // 重读：他人已把余额扣到 30
        Member fresher = memberWithBalance("30");
        when(memberRepository.findById(4L)).thenReturn(Optional.of(poor), Optional.of(fresher));

        BizException ex = assertThrows(BizException.class,
                () -> service.consume(4L, consumeRequest("100", "AP-001")));

        assertEquals(2002, ex.getCode());
        verify(memberRepository, never()).insertBalanceLogs(any());
    }

    @Test
    @DisplayName("原子扣减 0 行但余额充足 → 409（version 冲突，应刷新重试）")
    void shouldReportConcurrentConflict() {
        Member rich = memberWithBalance("1000");
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(rich));
        when(memberRepository.atomicConsume(eq(4L), any(), anyInt(), any(MemberLevel.class), anyInt())).thenReturn(0);
        when(memberRepository.findById(4L)).thenReturn(Optional.of(rich), Optional.of(rich));

        BizException ex = assertThrows(BizException.class,
                () -> service.consume(4L, consumeRequest("100", "AP-001")));

        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("消费成功：流水与资金变动同事务落库，响应反映扣后状态")
    void shouldPersistLogsOnSuccessfulConsume() {
        Member rich = memberWithBalance("1000");
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(rich));
        when(memberRepository.atomicConsume(eq(4L), any(), eq(100), any(MemberLevel.class), anyInt())).thenReturn(1);

        MemberResponse resp = service.consume(4L, consumeRequest("100", "AP-001"));

        assertEquals("900.00", resp.getBalance());
        assertEquals(100, resp.getPoints());
        verify(memberRepository).insertBalanceLogs(any());
        verify(memberRepository).insertPointLogs(any());
    }

    @Test
    @DisplayName("充值成功：赠款计入原子入账总额（RECHARGE+GIFT 两笔流水）")
    void shouldCreditGiftInAtomicRecharge() {
        Member fresh = Member.create("M20261024-0001", "13800000004");
        fresh.assignId(4L);
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(fresh));
        when(memberRepository.atomicRecharge(eq(4L), any(), anyInt())).thenReturn(1);

        MemberResponse resp = service.recharge(4L, rechargeRequest("500", "RC-001"));

        assertEquals("530.00", resp.getBalance(), "500 实付 + 30 赠送");
        verify(memberRepository).atomicRecharge(eq(4L), eq(new BigDecimal("530.00")), anyInt());
        verify(memberRepository).insertBalanceLogs(argThat(logs -> logs.size() == 2));
    }

    // ==================== RBAC 数据级 ====================

    @Test
    @DisplayName("顾客访问他人会员 → 403（数据级第 ③ 层）")
    void shouldBlockCustomerAccessingOthers() {
        Member other = memberWithBalance("1000");          // id = 4
        // 当前顾客自己的会员 id = 5，访问 4 即越权
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 5L, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(other));

        BizException ex = assertThrows(BizException.class,
                () -> service.getById(4L));

        assertEquals(403, ex.getCode());
    }

    @Test
    @DisplayName("顾客访问自己的会员放行（memberId 与路径 id 一致）")
    void shouldAllowCustomerAccessingSelf() {
        Member self = memberWithBalance("1000");           // id = 4
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 4L, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(self));

        MemberResponse resp = service.getById(4L);

        assertEquals("1000.00", resp.getBalance());
    }

    @Test
    @DisplayName("顾客给自己充值放行（memberId 与路径 id 一致）")
    void shouldAllowCustomerRechargingSelf() {
        Member self = memberWithBalance("1000");
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 4L, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(self));
        when(memberRepository.atomicRecharge(eq(4L), any(), anyInt())).thenReturn(1);

        MemberResponse resp = service.recharge(4L, rechargeRequest("100", "RC-002"));

        assertEquals("1100.00", resp.getBalance());
    }

    @Test
    @DisplayName("顾客执行消费扣减 → 403（仅管理员/店长）")
    void shouldBlockCustomerConsuming() {
        Member self = memberWithBalance("1000");
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 4L, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(self));

        BizException ex = assertThrows(BizException.class,
                () -> service.consume(4L, consumeRequest("10", "AP-001")));

        assertEquals(403, ex.getCode());
        verify(memberRepository, never()).atomicConsume(any(), any(), anyInt(), any(MemberLevel.class), anyInt());
    }

    @Test
    @DisplayName("冻结会员充值 → 2004")
    void shouldRejectRechargeOnFrozen() {
        Member frozen = memberWithBalance("1000");
        frozen.getAccount().setStatus(MemberStatus.FROZEN);
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(frozen));

        BizException ex = assertThrows(BizException.class,
                () -> service.recharge(4L, rechargeRequest("100", "RC-003")));

        assertEquals(2004, ex.getCode());
    }

    @Test
    void repeatedRechargeDoesNotCreditOrOpenCardAgain() {
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 4L, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(memberWithBalance("1100")));
        when(memberPayments.findRecharge(4L, "RC-IDEMPOTENT")).thenReturn(new BigDecimal("100"));
        assertEquals("1100.00", service.recharge(4L, rechargeRequest("100", "RC-IDEMPOTENT")).getBalance());
        verify(memberRepository, never()).atomicRecharge(any(), any(), anyInt());
        verify(memberPayments, never()).recordRecharge(any(), any(), any());
        verify(memberPayments, never()).openCard(any(), any());
    }

    @Test
    void repeatedRechargeWithChangedAmountIsRejected() {
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 4L, Set.of()));
        when(memberRepository.findById(4L)).thenReturn(Optional.of(memberWithBalance("1100")));
        when(memberPayments.findRecharge(4L, "RC-IDEMPOTENT")).thenReturn(new BigDecimal("100"));
        assertEquals(409, assertThrows(BizException.class,
                () -> service.recharge(4L, rechargeRequest("200", "RC-IDEMPOTENT"))).getCode());
        verify(memberRepository, never()).atomicRecharge(any(), any(), anyInt());
    }

    // ==================== 测试辅助 ====================

    private CreateMemberRequest request(String phone) {
        CreateMemberRequest r = new CreateMemberRequest();
        r.setPhone(phone);
        return r;
    }

    private RechargeRequest rechargeRequest(String amount, String bizNo) {
        RechargeRequest r = new RechargeRequest();
        r.setAmount(new BigDecimal(amount));
        r.setBizNo(bizNo);
        return r;
    }

    private ConsumeRequest consumeRequest(String amount, String bizNo) {
        ConsumeRequest r = new ConsumeRequest();
        r.setAmount(new BigDecimal(amount));
        r.setBizNo(bizNo);
        return r;
    }

    /** 造一个带余额的会员（经真实领域路径充值，保证不变量自洽） */
    /**
     * 构造「余额恰好为 X」的会员。
     *
     * <p>用 {@link Member#restore} 而非 {@code create + recharge}：充值会触发档位
     * 赠送（≥1000 送 80），实际余额会偏离传入值，污染响应断言。赠送规则由
     * {@code shouldCreditGiftInAtomicRecharge} 单独覆盖。
     */
    private Member memberWithBalance(String balance) {
        Member m = Member.restore(4L, "M20261024-0001", "138****0004", "hash",
                MemberLevel.NORMAL, Money.of(balance), 0, Money.zero(),
                MemberStatus.ACTIVE, 0, null, null);
        m.assignId(4L);
        return m;
    }

    private void login(CurrentUser user) {
        SecurityContextHolder.setContext(new SecurityContextImpl(
                new UsernamePasswordAuthenticationToken(user, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.role())))));
    }
}
