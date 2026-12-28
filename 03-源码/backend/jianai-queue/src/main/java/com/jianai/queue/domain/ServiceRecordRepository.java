package com.jianai.queue.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ServiceRecordRepository {
    void insert(ServiceRecord record);
    ServiceRecord findByTicketId(Long ticketId);
    void finish(Long ticketId, LocalDateTime time);
    List<ServiceHistoryEntry> findByDate(Long storeId, Long barberId, LocalDate date);
}
