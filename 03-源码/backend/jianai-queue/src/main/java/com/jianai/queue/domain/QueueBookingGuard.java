package com.jianai.queue.domain;

import java.time.LocalDateTime;

/** Verifies that a proposed service fits before the next booking for this barber. */
public interface QueueBookingGuard {
    void walkInStarted(QueueTicket ticket, Long serviceId, String name, java.math.BigDecimal price);
    void walkInFinished(QueueTicket ticket);
    void verifyOpen(Long storeId, Long barberId, LocalDateTime start, LocalDateTime end);

    void verifyServiceWindow(Long barberId, String appointmentNo, LocalDateTime start, LocalDateTime end);
}
