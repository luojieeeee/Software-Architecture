package com.jianai.member.application;

import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.member.domain.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class MemberSettlementServiceTest {
    private MemberRepository members;
    private MemberPaymentRepository payments;
    private MemberSettlementService service;

    @BeforeEach
    void setup() {
        members = mock(MemberRepository.class);
        payments = mock(MemberPaymentRepository.class);
        service = new MemberSettlementService(members, payments);
        when(members.findById(4L)).thenReturn(Optional.of(member("100", 20, MemberStatus.ACTIVE)));
        when(payments.settleAccount(any(), any(), any(), anyInt(), anyInt())).thenReturn(1);
        when(payments.refundAccount(any(), any(), any(), anyInt())).thenReturn(1);
    }

    @Test
    void anonymousCashPaymentWritesVoucherWithoutInventingMember() {
        service.settle(null,"P-ANON","A-ANON",1L,"洗剪吹",3,new BigDecimal("68.00"));
        var voucher = ArgumentCaptor.forClass(MemberConsumption.class);
        verify(payments).insertConsumption(voucher.capture());
        assertNull(voucher.getValue().getMemberId());
        assertFalse(voucher.getValue().getAccountSettled());
        verifyNoInteractions(members);
        verify(payments,never()).lockAccount(any());
    }
    @Test
    void anonymousOnlinePaymentIsRejected() {
        assertThrows(BizException.class, () -> service.settle(null,"P","A",1L,"洗剪吹",2,new BigDecimal("68")));
        verify(payments,never()).insertConsumption(any());
    }

    @Test
    void superIdentityGives88PercentEvenWithZeroBalance() {
        when(members.findById(4L)).thenReturn(Optional.of(member("0", 0, MemberStatus.ACTIVE)));
        when(payments.findCard(4L)).thenReturn(new MemberCard());
        assertEquals(new BigDecimal("0.88"), service.discountRate(4L));
        assertTrue(service.isSuperMember(4L));
    }

    @Test
    void ordinaryIdentityUsesOriginalPrice() {
        assertEquals(BigDecimal.ONE, service.discountRate(4L));
        assertFalse(service.isSuperMember(4L));
    }

    @Test
    void balanceSettlementWritesDebitPointsAndConsumptionUnderAccountLock() {
        when(payments.findCard(4L)).thenReturn(new MemberCard());
        settle(1, "88");
        var ordered = inOrder(payments, members);
        ordered.verify(payments).lockAccount(4L);
        ordered.verify(payments).findConsumption("P1");
        ordered.verify(members).findById(4L);
        verify(payments).settleAccount(eq(4L), eq(new BigDecimal("88")), eq(new BigDecimal("88")), eq(88), anyInt());
        ArgumentCaptor<MemberConsumption> captured = ArgumentCaptor.forClass(MemberConsumption.class);
        verify(payments).insertConsumption(captured.capture());
        assertEquals("洗剪吹", captured.getValue().getServiceName());
        assertEquals(88, captured.getValue().getEarnedPoints());
        verify(members).insertBalanceLogs(argThat(logs -> logs.size() == 1 && logs.get(0).getBalanceAfter().amount().compareTo(new BigDecimal("12")) == 0));
        verify(members).insertPointLogs(argThat(logs -> logs.get(0).getPointsAfter() == 108));
    }

    @Test
    void onlineAndCashSettlementLeaveBalanceWithConsumptionRecord() {
        settle(2, "88");
        settle(3, "88");
        verify(payments, times(2)).settleAccount(eq(4L), eq(new BigDecimal("88")), eq(BigDecimal.ZERO), eq(88), anyInt());
        verify(members, never()).insertBalanceLogs(any());
        verify(payments, times(2)).insertConsumption(any());
    }

    @Test
    void insufficientBalanceAndOrdinaryBalanceAreRejectedBeforeMutation() {
        assertThrows(BizException.class, () -> settle(1, "88"));
        when(payments.findCard(4L)).thenReturn(new MemberCard());
        assertThrows(BizException.class, () -> settle(1, "101"));
        verify(payments, never()).settleAccount(any(), any(), any(), anyInt(), anyInt());
        verify(payments, never()).insertConsumption(any());
    }

    @Test
    void frozenMemberCannotMakeNewReservationOrPayment() {
        when(members.findById(4L)).thenReturn(Optional.of(member("100", 20, MemberStatus.FROZEN)));
        assertThrows(BizException.class, () -> service.discountRate(4L));
        assertThrows(BizException.class, () -> settle(2, "88"));
    }

    @Test
    void matchingRepeatedSettlementReturnsWithoutDebit() {
        when(payments.findConsumption("P1")).thenReturn(consumption(1, true));
        settle(1, "88");
        verify(payments, never()).settleAccount(any(), any(), any(), anyInt(), anyInt());
        verify(payments, never()).insertConsumption(any());
    }

    @Test
    void reusedPaymentNumberWithDifferentMethodIsRejected() {
        when(payments.findConsumption("P1")).thenReturn(consumption(1, true));
        assertThrows(BizException.class, () -> settle(2, "88"));
    }

    @Test
    void refundReturnsBalanceEvenWhenFrozenAndClampsPointRecovery() {
        when(payments.findConsumption("P1")).thenReturn(consumption(1, true));
        when(members.findById(4L)).thenReturn(Optional.of(member("12", 20, MemberStatus.FROZEN)));
        service.refund("P1");
        verify(payments).refundAccount(4L, new BigDecimal("88"), new BigDecimal("88"), 20);
        verify(members).insertBalanceLogs(argThat(logs -> logs.get(0).getBalanceAfter().amount().compareTo(new BigDecimal("100")) == 0));
        verify(payments).markRefunded("P1");
    }

    @Test
    void onlineRefundReversesSpendingAndPointsWithoutAddingStoredBalance() {
        when(payments.findConsumption("P1")).thenReturn(consumption(2, true));
        service.refund("P1");
        verify(payments).refundAccount(4L, new BigDecimal("88"), BigDecimal.ZERO, 20);
        verify(members, never()).insertBalanceLogs(any());
    }

    @Test
    void legacyMockPaymentRefundDoesNotCreateMoney() {
        when(payments.findConsumption("P1")).thenReturn(consumption(1, false));
        service.refund("P1");
        verify(payments).markRefunded("P1");
        verify(payments, never()).refundAccount(any(), any(), any(), anyInt());
    }

    @Test
    void repeatedRefundDoesNotChangeAccount() {
        MemberConsumption existing = consumption(1, true);
        existing.setRefunded(true);
        when(payments.findConsumption("P1")).thenReturn(existing);
        service.refund("P1");
        verify(payments, never()).refundAccount(any(), any(), any(), anyInt());
    }

    private void settle(int type, String amount) {
        service.settle(4L, "P1", "A1", 1L, "洗剪吹", type, new BigDecimal(amount));
    }

    private MemberConsumption consumption(int payType, boolean accountSettled) {
        MemberConsumption row = new MemberConsumption();
        row.setMemberId(4L);
        row.setAmount(new BigDecimal("88"));
        row.setPayType(payType);
        row.setEarnedPoints(88);
        row.setRefunded(false);
        row.setAccountSettled(accountSettled);
        return row;
    }

    private Member member(String balance, int points, MemberStatus status) {
        return Member.restore(4L, "M4", "138****0004", "hash", MemberLevel.NORMAL, Money.of(balance),
                points, Money.of("100"), status, 0, LocalDateTime.now(), LocalDateTime.now());
    }
}
