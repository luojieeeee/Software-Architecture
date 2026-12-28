package com.jianai.queue.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface QueueTicketRepository {
    QueueTicket save(QueueTicket ticket);

    Optional<QueueTicket> findById(Long id);

    Optional<QueueTicket> findByAppointmentNo(String appointmentNo);

    Optional<QueueTicket> findLatestByMember(Long memberId);

    Optional<QueueTicket> findServingByBarber(Long barberId);

    List<QueueTicket> findActiveByStore(Long storeId, Long barberId);

    List<QueueTicket> findDueServices(LocalDateTime now);

    List<QueueTicket> findExpiredWaitingOrCalled(LocalDateTime now);

    int maxSeqNo(Long storeId, Long barberId, LocalDate date);
}
