package com.jianai.appointment.application;

import com.jianai.appointment.application.payment.PaymentApplicationService;
import com.jianai.appointment.domain.*;
import com.jianai.appointment.domain.payment.*;
import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.common.domain.Money;
import com.jianai.common.security.CurrentUser;
import com.jianai.member.domain.MemberSettlement;
import com.jianai.queue.domain.*;
import com.jianai.service.domain.ServiceItemRepository;
import com.jianai.store.domain.StoreRepository;
import org.junit.jupiter.api.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AppointmentApplicationServiceTest {
    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final BarberRepository barbers = mock(BarberRepository.class);
    private final PaymentOrderRepository payments = mock(PaymentOrderRepository.class);
    private final AppointmentQueue queue = mock(AppointmentQueue.class);
    private final QueueTicketRepository tickets = mock(QueueTicketRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private AppointmentApplicationService service;
    private Appointment appointment;

    @BeforeEach
    void setup() {
        service = new AppointmentApplicationService(appointments, mock(MemberBookingGuard.class), events, mock(StoreRepository.class), barbers,
                mock(ServiceItemRepository.class), mock(SlotAvailabilityService.class),
                mock(AppointmentEventPublisher.class), payments, mock(AppointmentNoGenerator.class),
                mock(PaymentNoGenerator.class), queue, tickets, mock(MemberSettlement.class),
                mock(PaymentApplicationService.class));
        appointment = Appointment.restore(10L, "AP-10", 1L, 2L, 4L, 3L, LocalDate.now(),
                LocalTime.of(10, 0), LocalTime.of(10, 30), AppointmentStatus.IN_SERVICE,
                Money.of("88"), null, 0, LocalDateTime.now(), LocalDateTime.now());
        when(appointments.findById(10L)).thenReturn(Optional.of(appointment));
        when(appointments.findByIdForUpdate(10L)).thenReturn(Optional.of(appointment));
        when(appointments.findByAppointmentNo("AP-10")).thenReturn(Optional.of(appointment));
        when(appointments.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(barbers.findByIdForUpdate(2L)).thenReturn(Optional.of(mock(Barber.class)));
        CurrentUser admin = new CurrentUser(1L, "admin", "ADMIN", null, null, null, Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
    }

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void completingUnpaidServiceKeepsOrderAwaitingPaymentAndReleasesQueue() {
        assertEquals(6, service.complete(10L).getStatus());
        verify(queue).finishAppointment("AP-10");
        verify(events).publishEvent(any(com.jianai.common.event.ReportFactsChangedEvent.class));
    }

    @Test
    void completingPaidServiceCompletesOrder() {
        paid();
        assertEquals(3, service.complete(10L).getStatus());
        verify(queue).finishAppointment("AP-10");
    }

    @Test
    void dueUnpaidServiceBecomesAwaitingPayment() {
        due();
        service.finishDueService(8L, 2L, LocalDateTime.now());
        assertEquals(AppointmentStatus.AWAITING_PAYMENT, appointment.getStatus());
        verify(appointments).save(appointment);
    }

    @Test
    void duePaidServiceCompletesOrder() {
        due();
        paid();
        service.finishDueService(8L, 2L, LocalDateTime.now());
        assertEquals(AppointmentStatus.COMPLETED, appointment.getStatus());
    }

    @Test
    void expiredPendingCashReservationBecomesNoShow() {
        appointment.setStatus(AppointmentStatus.PENDING);
        service.markExpiredNoShow(10L,LocalDate.now().atTime(10,1));
        assertEquals(AppointmentStatus.NO_SHOW,appointment.getStatus());
    }
    @Test
    void checkedInCustomerIsProtectedFromNoShowTask() {
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        when(tickets.findByAppointmentNo("AP-10")).thenReturn(Optional.of(QueueTicket.create("A",1L,2L,4L,"AP-10",1,LocalDate.now())));
        service.markExpiredNoShow(10L,LocalDate.now().atTime(10,1));
        assertEquals(AppointmentStatus.CONFIRMED,appointment.getStatus());
    }
    @Test
    void futureCashReservationKeepsItsSlot() {
        appointment.setStatus(AppointmentStatus.PENDING);
        service.markExpiredNoShow(10L,LocalDate.now().atTime(9,15));
        assertEquals(AppointmentStatus.PENDING,appointment.getStatus());
    }

    private void paid() {
        PaymentOrder order = PaymentOrder.restore(20L, "PAY-20", 10L, PayType.MOCK_ONLINE,
                Money.of("88"), PaymentStatus.PAID, LocalDateTime.now(), null, 0,
                LocalDateTime.now(), LocalDateTime.now());
        when(payments.findByAppointmentId(10L)).thenReturn(Optional.of(order));
    }

    private void due() {
        QueueTicket ticket = QueueTicket.create("A001", 1L, 2L, 4L, "AP-10", 1, LocalDate.now());
        when(tickets.findById(8L)).thenReturn(Optional.of(ticket));
        when(queue.finishIfDue(eq(8L), any())).thenReturn(true);
    }
}
