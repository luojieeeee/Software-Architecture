package com.jianai.queue.infrastructure.persistence;

import com.jianai.queue.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ServiceRecordRepositoryImpl implements ServiceRecordRepository {
    private final ServiceRecordMapper mapper;
    public void insert(ServiceRecord record) { mapper.insert(record); }
    public ServiceRecord findByTicketId(Long ticketId) { return mapper.findByTicketId(ticketId); }
    public void finish(Long ticketId, LocalDateTime time) { mapper.finish(ticketId, time); }
    public List<ServiceHistoryEntry> findByDate(Long storeId, Long barberId, LocalDate date) {
        return mapper.findByDate(storeId, barberId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }
}
