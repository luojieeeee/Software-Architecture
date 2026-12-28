package com.jianai.appointment.application;

import com.jianai.appointment.application.payment.PaymentApplicationService;
import com.jianai.appointment.domain.*;
import com.jianai.appointment.domain.payment.*;
import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.security.CurrentUser;
import com.jianai.member.domain.MemberSettlement;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class PaymentApplicationServiceTest {
    private PaymentOrderRepository orders;
    private AppointmentRepository appointments;
    private PaymentGateway gateway;
    private MemberSettlement settlement;
    private PaymentApplicationService service;
    private Appointment appointment;
    private PaymentOrder order;

    @BeforeEach
    void setup() {
        orders = mock(PaymentOrderRepository.class);
        appointments = mock(AppointmentRepository.class);
        gateway = mock(PaymentGateway.class);
        settlement = mock(MemberSettlement.class);
        service = new PaymentApplicationService(orders, appointments, gateway, settlement, mock(org.springframework.context.ApplicationEventPublisher.class));
        appointment = Appointment.restore(10L, "AP-10", 1L, 2L, 4L, 3L, LocalDate.now(),
                LocalTime.of(10, 0), LocalTime.of(10, 30), AppointmentStatus.AWAITING_PAYMENT,
                Money.of("88"), null, 0, LocalDateTime.now(), LocalDateTime.now());
        appointment.setServiceName("洗剪吹");
        order = PaymentOrder.restore(20L, "PAY-20", 10L, PayType.MOCK_ONLINE, Money.of("88"),
                PaymentStatus.CREATED, null, null, 0, LocalDateTime.now(), LocalDateTime.now());
        when(orders.findById(20L)).thenAnswer(inv -> Optional.of(order));
        when(orders.findByAppointmentId(10L)).thenAnswer(inv -> Optional.of(order));
        when(appointments.findByIdForUpdate(10L)).thenReturn(Optional.of(appointment));
        login("CUSTOMER", null, 4L);
    }

    @AfterEach
    void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void balancePaymentSettlesAndCompletesAwaitingOrderOnce() {
        when(settlement.isSuperMember(4L)).thenReturn(true);
        assertEquals(2, service.pay(20L, 1).status);
        assertEquals(AppointmentStatus.COMPLETED, appointment.getStatus());
        service.pay(20L, 1);
        service.callback(10L, false);
        verify(settlement, times(1)).settle(4L, "PAY-20", "AP-10", 1L, "洗剪吹", 1, new BigDecimal("88.00"));
        verifyNoInteractions(gateway);
        assertEquals(PaymentStatus.PAID, order.getStatus());
    }

    @Test
    void ordinaryMemberCannotPayFromBalance() {
        assertThrows(BizException.class, () -> service.pay(20L, 1));
        verify(settlement, never()).settle(any(), any(), any(), any(), any(), anyInt(), any());
        assertEquals(PaymentStatus.CREATED, order.getStatus());
    }

    @Test
    void customerSelectingCashStaysUnpaidUntilManagerCollects() {
        assertEquals(1, service.pay(20L, 3).status);
        assertEquals(AppointmentStatus.AWAITING_PAYMENT, appointment.getStatus());
        verify(settlement, never()).settle(any(), any(), any(), any(), any(), anyInt(), any());
        login("MANAGER", 1L, null);
        assertEquals(2, service.pay(20L, 3).status);
        verify(settlement).settle(4L, "PAY-20", "AP-10", 1L, "洗剪吹", 3, new BigDecimal("88.00"));
    }

    @Test
    void managerCannotDebitCustomerBalance() {
        login("MANAGER", 1L, null);
        assertThrows(BizException.class, () -> service.pay(20L, 1));
        assertThrows(BizException.class, () -> service.pay(20L, 2));
        verifyNoInteractions(settlement, gateway);
    }

    @Test
    void managerFromAnotherStoreCannotCollect() {
        login("MANAGER", 2L, null);
        assertThrows(BizException.class, () -> service.pay(20L, 3));
        verify(orders, never()).save(any());
    }

    @Test
    void failedOnlinePaymentCanRetryWithoutPrematureCompletion() {
        when(gateway.pay(any(), any())).thenReturn(new PaymentResult(false, "FAIL"), new PaymentResult(true, "OK"));
        assertEquals(5, service.pay(20L, 2).status);
        assertEquals(AppointmentStatus.AWAITING_PAYMENT, appointment.getStatus());
        verify(settlement, never()).settle(any(), any(), any(), any(), any(), anyInt(), any());
        assertEquals(2, service.pay(20L, 2).status);
        assertEquals(AppointmentStatus.COMPLETED, appointment.getStatus());
    }

    @Test
    void onlineGatewayTimeoutLeavesOrderRetryable() {
        when(gateway.pay(any(), any()))
                .thenThrow(new RuntimeException("gateway timeout"))
                .thenReturn(new PaymentResult(true, "OK"));

        assertThrows(RuntimeException.class, () -> service.pay(20L, 2));
        assertEquals(PaymentStatus.CREATED, order.getStatus());
        assertEquals(AppointmentStatus.AWAITING_PAYMENT, appointment.getStatus());
        verify(settlement, never()).settle(any(), any(), any(), any(), any(), anyInt(), any());

        assertEquals(2, service.pay(20L, 2).status);
        assertEquals(PaymentStatus.PAID, order.getStatus());
        assertEquals(AppointmentStatus.COMPLETED, appointment.getStatus());
        verify(settlement, times(1)).settle(any(), any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void paymentDuringServiceKeepsServiceStatus() {
        appointment.setStatus(AppointmentStatus.IN_SERVICE);
        when(gateway.pay(any(), any())).thenReturn(new PaymentResult(true, "OK"));
        service.pay(20L, 2);
        assertEquals(AppointmentStatus.IN_SERVICE, appointment.getStatus());
    }

    @Test
    void cashOrderCannotBePaidThroughOnlineCallback() {
        order.setPayType(PayType.CASH);
        assertThrows(BizException.class, () -> service.callback(10L, true));
        verifyNoInteractions(settlement);
    }

    @Test
    void canceledUnpaidOrderClosesAndIgnoresLateCallback() {
        appointment.setStatus(AppointmentStatus.CANCELED);
        service.closeForAppointment(appointment);
        service.callback(10L, true);
        assertEquals(PaymentStatus.CLOSED, order.getStatus());
        verifyNoInteractions(settlement, gateway);
    }

    @Test
    void duplicateSuccessfulCallbacksSettleOnlyOnce() {
        service.callback(10L, true);
        service.callback(10L, true);

        assertEquals(PaymentStatus.PAID, order.getStatus());
        verify(settlement, times(1)).settle(4L, "PAY-20", "AP-10", 1L,
                "洗剪吹", PayType.MOCK_ONLINE.getCode(), new BigDecimal("88.00"));
        verify(orders, times(1)).save(order);
    }

    @Test
    void cancellationRefundsPaidBalanceOnlyOnce() {
        order.setPayType(PayType.BALANCE);
        order.setStatus(PaymentStatus.PAID);
        appointment.setStatus(AppointmentStatus.CANCELED);
        service.closeForAppointment(appointment);
        service.closeForAppointment(appointment);
        verify(settlement, times(1)).refund("PAY-20");
        assertEquals(PaymentStatus.REFUNDED, order.getStatus());
        verifyNoInteractions(gateway);
    }

    @Test
    void completedOnlinePaymentRefundUsesGatewayAndAccount() {
        appointment.setStatus(AppointmentStatus.COMPLETED);
        order.setStatus(PaymentStatus.PAID);
        login("MANAGER", 1L, null);
        when(gateway.refund(any(), any())).thenReturn(new PaymentResult(true, "REFUND"));
        service.refund(20L);
        service.refund(20L);
        verify(gateway, times(1)).refund(eq("PAY-20"), any());
        verify(settlement, times(1)).refund("PAY-20");
        assertEquals(new BigDecimal("88.00"), order.getRefundAmount().amount());
    }

    @Test
    void failedOnlineRefundKeepsPaymentPaidForRetry() {
        appointment.setStatus(AppointmentStatus.COMPLETED);
        order.setStatus(PaymentStatus.PAID);
        login("MANAGER", 1L, null);
        when(gateway.refund(any(), any()))
                .thenReturn(new PaymentResult(false, "REFUND_FAILED"))
                .thenReturn(new PaymentResult(true, "REFUND_OK"));

        assertThrows(BizException.class, () -> service.refund(20L));
        assertEquals(PaymentStatus.PAID, order.getStatus());
        verify(settlement, never()).refund(any());

        service.refund(20L);
        assertEquals(PaymentStatus.REFUNDED, order.getStatus());
        verify(gateway, times(2)).refund(eq("PAY-20"), any());
        verify(settlement, times(1)).refund("PAY-20");
    }

    @Test
    void customerCannotRefundDirectlyOrPayInvalidType() {
        assertThrows(BizException.class, () -> service.refund(20L));
        assertThrows(BizException.class, () -> service.pay(20L, 99));
    }

    @Test
    void onlinePaymentConfirmsPendingAppointment() {
        pendingTomorrow();
        when(gateway.pay(any(), any())).thenReturn(new PaymentResult(true,"OK"));
        service.pay(20L,2);
        assertEquals(AppointmentStatus.CONFIRMED,appointment.getStatus());
        verify(appointments).save(appointment);
    }
    @Test
    void failedPaymentKeepsPendingAppointment() {
        pendingTomorrow();
        when(gateway.pay(any(), any())).thenReturn(new PaymentResult(false,"FAIL"));
        service.pay(20L,2);
        assertEquals(AppointmentStatus.PENDING,appointment.getStatus());
    }
    @Test
    void cashSelectionConfirmsPendingAppointmentWithoutCollecting() {
        pendingTomorrow();
        service.pay(20L,3);
        assertEquals(AppointmentStatus.CONFIRMED,appointment.getStatus());
        assertEquals(PaymentStatus.CREATED,order.getStatus());
        verify(settlement,never()).settle(any(),any(),any(),any(),any(),anyInt(),any());
    }
    private void pendingTomorrow() {
        appointment = Appointment.restore(10L,"AP-10",1L,2L,4L,3L,LocalDate.now().plusDays(1),
                LocalTime.of(10,0),LocalTime.of(10,45),AppointmentStatus.PENDING,Money.of(88),null,0,null,null);
        when(appointments.findByIdForUpdate(10L)).thenAnswer(inv -> Optional.of(appointment));
    }

    private void login(String role, Long storeId, Long memberId) {
        CurrentUser user = new CurrentUser(4L, "test", role, storeId, null, memberId, Set.of());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "", List.of()));
    }
}
