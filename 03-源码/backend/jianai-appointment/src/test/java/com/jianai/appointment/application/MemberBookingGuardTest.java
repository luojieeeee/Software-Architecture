package com.jianai.appointment.application;

import com.jianai.appointment.domain.*;
import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MemberBookingGuardTest {
    private final AppointmentRepository orders = mock(AppointmentRepository.class);
    private final MemberBookingGuard guard = new MemberBookingGuard(orders);
    private final LocalDate day = LocalDate.of(2027,1,3);
    private Appointment order(LocalTime start, LocalTime end) {
        return Appointment.restore(1L,"A",1L,9L,3L,1L,day,start,end,AppointmentStatus.CONFIRMED,Money.of(68),null,0,null,null);
    }
    @Test void rejectsOverlappingAppointmentAtAnotherBarber() {
        when(orders.findOccupyingByMember(3L)).thenReturn(List.of(order(LocalTime.NOON,LocalTime.of(13,0))));
        assertThrows(BizException.class, () -> guard.verify(3L,day.atTime(12,15),day.atTime(12,45)));
        var sequence = inOrder(orders);
        sequence.verify(orders).lockMember(3L);
        sequence.verify(orders).findOccupyingByMember(3L);
    }
    @Test void adjacentAppointmentsAreAllowed() {
        when(orders.findOccupyingByMember(3L)).thenReturn(List.of(order(LocalTime.NOON,LocalTime.of(13,0))));
        assertDoesNotThrow(() -> guard.verify(3L,day.atTime(13,0),day.atTime(13,45)));
    }
    @Test void overnightAppointmentConflictsOnFollowingDate() {
        when(orders.findOccupyingByMember(3L)).thenReturn(List.of(order(LocalTime.of(23,30),LocalTime.of(0,30))));
        assertThrows(BizException.class, () -> guard.verify(3L,day.plusDays(1).atTime(0,15),day.plusDays(1).atTime(1,0)));
    }
    @Test void anonymousWalkInHasNoMemberLock() {
        guard.verify(null,day.atTime(10,0),day.atTime(10,45));
        verifyNoInteractions(orders);
    }
}
