package com.jianai.queue.job;

import com.jianai.queue.application.QueueApplicationService;
import com.jianai.queue.domain.QueueTicket;
import com.jianai.queue.domain.QueueTicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class QueueCleanupJob {
    private final QueueTicketRepository tickets;
    private final QueueApplicationService queue;

    @Scheduled(fixedDelay = 10_000)
    public void expireTickets() {
        LocalDateTime now = LocalDateTime.now();
        for (QueueTicket ticket : tickets.findExpiredWaitingOrCalled(now)) {
            try {
                queue.expireTicket(ticket.getId(), now);
            } catch (RuntimeException e) {
                log.warn("清理排队号失败 id={}", ticket.getId(), e);
            }
        }
    }
}
