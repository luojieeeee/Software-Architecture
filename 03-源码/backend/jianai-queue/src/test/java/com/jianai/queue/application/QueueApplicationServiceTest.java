package com.jianai.queue.application;

import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberLevel;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.security.CurrentUser;
import com.jianai.queue.domain.QueueBookingGuard;
import com.jianai.queue.domain.QueueStatus;
import com.jianai.queue.domain.QueueTicket;
import com.jianai.queue.domain.QueueTicketRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QueueApplicationServiceTest {
    private final QueueTicketRepository tickets = mock(QueueTicketRepository.class);
    private final QueueTicketNoGenerator numbers = mock(QueueTicketNoGenerator.class);
    private final BarberRepository barbers = mock(BarberRepository.class);
    private final QueueBookingGuard bookings = mock(QueueBookingGuard.class);
    private final QueueApplicationService service = new QueueApplicationService(tickets, numbers, barbers, bookings, mock(com.jianai.service.domain.ServiceItemRepository.class), mock(com.jianai.queue.domain.ServiceRecordRepository.class), mock(org.springframework.context.ApplicationEventPublisher.class));

    @BeforeEach
    void setUp() {
        var admin = new CurrentUser(1L, "admin", "ADMIN", null, Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
        Barber barber = Barber.create(1L, "Demo", "13811111111", BarberLevel.BARBER);
        when(barbers.findByIdForUpdate(1L)).thenReturn(Optional.of(barber));
        when(tickets.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void clearUser() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cannotCallPastHeadOfBarberQueue() {
        QueueTicket head = ticket(1L, 1);
        QueueTicket next = ticket(2L, 2);
        when(tickets.findById(2L)).thenReturn(Optional.of(next));
        when(tickets.findActiveByStore(1L, 1L)).thenReturn(List.of(head, next));

        assertThrows(BizException.class, () -> service.call(2L));
        verify(tickets, never()).save(any());
    }

    @Test
    void callRecordsServerTimeAndServiceRetainsBarberUntilEnd() {
        QueueTicket head = ticket(1L, 1);
        when(tickets.findById(1L)).thenReturn(Optional.of(head));
        when(tickets.findActiveByStore(1L, 1L)).thenReturn(List.of(head));

        assertEquals(QueueStatus.CALLING.getCode(), service.call(1L).getStatus());
        assertNotNull(head.getCalledAt());
        service.startWalkIn(1L, 30);
        assertEquals(head.getServiceStartedAt().plusMinutes(30), head.getServiceEndsAt());
        assertFalse(service.finishIfDue(1L, head.getServiceEndsAt().minusNanos(1)));
        assertTrue(service.finishIfDue(1L, head.getServiceEndsAt()));
        assertEquals(QueueStatus.DONE, head.getStatus());
    }

    private QueueTicket ticket(Long id, int seq) {
        QueueTicket ticket = QueueTicket.create("A00" + seq, 1L, 1L, null, null, seq, LocalDate.now());
        ticket.assignId(id);
        return ticket;
    }
}
