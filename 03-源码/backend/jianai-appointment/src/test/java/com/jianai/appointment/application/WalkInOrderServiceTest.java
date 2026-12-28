package com.jianai.appointment.application;

import com.jianai.appointment.domain.*;
import com.jianai.appointment.domain.payment.*;
import com.jianai.barber.domain.*;
import com.jianai.common.domain.Money;
import com.jianai.member.domain.MemberSettlement;
import com.jianai.queue.domain.*;
import com.jianai.store.domain.*;
import org.junit.jupiter.api.*;
import org.springframework.context.ApplicationEventPublisher;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class WalkInOrderServiceTest {
    private final AppointmentRepository orders = mock(AppointmentRepository.class);
    private final PaymentOrderRepository payments = mock(PaymentOrderRepository.class);
    private final MemberSettlement members = mock(MemberSettlement.class);
    private final MemberBookingGuard guard = mock(MemberBookingGuard.class);
    private final StoreRepository stores = mock(StoreRepository.class);
    private final BarberRepository barbers = mock(BarberRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final AppointmentNoGenerator numbers = mock(AppointmentNoGenerator.class);
    private final PaymentNoGenerator paymentNumbers = mock(PaymentNoGenerator.class);
    private final WalkInOrderService service = new WalkInOrderService(orders,payments,numbers,paymentNumbers,
            members,guard,stores,barbers,mock(QueueTicketRepository.class),mock(ServiceRecordRepository.class),events);
    private QueueTicket ticket;
    @BeforeEach void setup() {
        ticket = QueueTicket.create("A001",1L,2L,null,null,1,LocalDate.now());
        ticket.assignId(8L);ticket.setStatus(QueueStatus.SERVING);
        ticket.setServiceStartedAt(LocalDateTime.now());ticket.setServiceEndsAt(LocalDateTime.now().plusMinutes(45));
        var store=mock(Store.class);when(store.getName()).thenReturn("门店");when(stores.findById(1L)).thenReturn(Optional.of(store));
        var barber=mock(Barber.class);when(barber.getName()).thenReturn("技师");when(barbers.findById(2L)).thenReturn(Optional.of(barber));
        when(numbers.generate()).thenReturn("AP-WALK");when(paymentNumbers.generate()).thenReturn("PAY-WALK");
        when(orders.save(any())).thenAnswer(inv -> { Appointment order=inv.getArgument(0);order.assignId(10L);return order; });
    }
    @Test void anonymousWalkInCreatesPricedOrderPaymentAndReviewReceipt() {
        service.started(ticket,1L,"洗剪吹",new BigDecimal("68"));
        var captor=org.mockito.ArgumentCaptor.forClass(Appointment.class);verify(orders).save(captor.capture());
        Appointment order=captor.getValue();assertEquals(1,order.getOrderSource());assertEquals(8L,order.getTicketId());
        assertNull(order.getMemberId());assertEquals(Money.of(68),order.getPayAmount());assertEquals(32,order.getReviewToken().length());
        var payment=org.mockito.ArgumentCaptor.forClass(PaymentOrder.class);verify(payments).save(payment.capture());
        assertEquals(PayType.CASH,payment.getValue().getPayType());assertEquals(10L,payment.getValue().getAppointmentId());
        verifyNoInteractions(members);
    }
    @Test void repeatedStartReusesExistingOrder() {
        when(orders.findByTicketId(8L)).thenReturn(Optional.of(mock(Appointment.class)));
        service.started(ticket,1L,"洗剪吹",new BigDecimal("68"));
        verify(orders,never()).save(any());verifyNoInteractions(payments);
    }
    @Test void finishingUnpaidWalkInLeavesOrderAwaitingPayment() {
        Appointment order=Appointment.restore(10L,"AP-WALK",1L,2L,null,1L,LocalDate.now(),LocalTime.of(10,0),LocalTime.of(10,45),AppointmentStatus.IN_SERVICE,Money.of(68),null,0,null,null);
        when(orders.findByTicketId(8L)).thenReturn(Optional.of(order));when(orders.findByIdForUpdate(10L)).thenReturn(Optional.of(order));
        service.finished(ticket);assertEquals(AppointmentStatus.AWAITING_PAYMENT,order.getStatus());verify(events).publishEvent(any(com.jianai.common.event.ReportFactsChangedEvent.class));
    }
    @Test void finishingPaidWalkInCompletesOrder() {
        Appointment order=Appointment.restore(10L,"AP-WALK",1L,2L,null,1L,LocalDate.now(),LocalTime.of(10,0),LocalTime.of(10,45),AppointmentStatus.IN_SERVICE,Money.of(68),null,0,null,null);
        var payment=PaymentOrder.create("PAY",10L,Money.of(68),PayType.CASH);payment.setStatus(PaymentStatus.PAID);
        when(orders.findByTicketId(8L)).thenReturn(Optional.of(order));when(orders.findByIdForUpdate(10L)).thenReturn(Optional.of(order));when(payments.findByAppointmentId(10L)).thenReturn(Optional.of(payment));
        service.finished(ticket);assertEquals(AppointmentStatus.COMPLETED,order.getStatus());
    }
}
