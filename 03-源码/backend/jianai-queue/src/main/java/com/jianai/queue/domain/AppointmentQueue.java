package com.jianai.queue.domain;

import java.time.LocalDateTime;

/** Queue operations composed with appointment changes in a transaction holding the barber lock. */
public interface AppointmentQueue {
    QueueTicket enqueueAppointment(Long storeId, Long barberId, Long memberId, String appointmentNo);

    void startAppointment(String appointmentNo, int minutes, LocalDateTime bookedEnd,
                          Long serviceId, String serviceName, java.math.BigDecimal originalAmount);

    void finishAppointment(String appointmentNo);
    void finishWalkInTicket(Long ticketId);

    void closeAppointmentTicket(String appointmentNo);

    boolean finishIfDue(Long ticketId, LocalDateTime now);
}
