package com.jianai.queue.application;

import com.jianai.queue.domain.QueueStatus;
import com.jianai.queue.domain.QueueTicket;

import java.time.LocalDateTime;

public final class QueueTicketWorkflow {
    private QueueTicketWorkflow() {
    }

    public static void transition(QueueTicket ticket, QueueStatus target) {
        QueueStatus current = ticket.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new IllegalStateException("排队状态不允许迁移：" + current.getLabel() + " → " + target.getLabel()
                    + "（票号 " + ticket.getTicketNo() + "）");
        }
        ticket.setStatus(target);
    }

    public static void skip(QueueTicket ticket, boolean timedOut) {
        if (ticket.getStatus() != QueueStatus.CALLING) {
            throw new IllegalStateException("仅叫号中的排队号可被跳过，当前状态：" + ticket.getStatus().getLabel());
        }
        int attempts = ticket.getSkipCount() + 1;
        QueueStatus target = timedOut || attempts >= 2 ? QueueStatus.SKIPPED : QueueStatus.WAITING;
        transition(ticket, target);
        ticket.setSkipCount(attempts);
        if (target == QueueStatus.WAITING) ticket.setQueueAt(LocalDateTime.now());
    }
}
