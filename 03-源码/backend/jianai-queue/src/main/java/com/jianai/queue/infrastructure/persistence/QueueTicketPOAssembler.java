package com.jianai.queue.infrastructure.persistence;

import com.jianai.queue.domain.QueueStatus;
import com.jianai.queue.domain.QueueTicket;
import org.springframework.stereotype.Component;

/**
 * QueueTicket 领域对象 ⇄ QueueTicketPO 转换器。
 *
 * <p>状态码未知时按「已跳过(SKIPPED)」处理：脏数据宁可当作已失效，
 * 也不能让它继续占用活跃队列（fail-safe）。
 */
@Component
public class QueueTicketPOAssembler {

    public QueueTicket toDomain(QueueTicketPO po) {
        if (po == null) {
            return null;
        }
        QueueStatus status = QueueStatus.fromCode(po.getStatus());
        QueueTicket ticket = QueueTicket.restore(
                po.getId(),
                po.getTicketNo(),
                po.getStoreId(),
                po.getBarberId(),
                po.getMemberId(),
                po.getAppointmentNo(),
                po.getSeqNo() == null ? 0 : po.getSeqNo(),
                po.getBizDate(),
                status == null ? QueueStatus.SKIPPED : status,
                po.getSkipCount() == null ? 0 : po.getSkipCount(),
                po.getCheckinAt(),
                po.getVersion() == null ? 0 : po.getVersion(),
                po.getCreatedAt(),
                po.getUpdatedAt());
        ticket.setQueueAt(po.getQueueAt());
        ticket.setCalledAt(po.getCalledAt());
        ticket.setServiceStartedAt(po.getServiceStartedAt());
        ticket.setServiceEndsAt(po.getServiceEndsAt());
        return ticket;
    }

    /** 领域对象 → 新 PO（不含 id/version/审计字段） */
    public QueueTicketPO toNewPO(QueueTicket ticket) {
        QueueTicketPO po = new QueueTicketPO();
        po.setTicketNo(ticket.getTicketNo());
        po.setStoreId(ticket.getStoreId());
        po.setBarberId(ticket.getBarberId());
        po.setMemberId(ticket.getMemberId());
        po.setAppointmentNo(ticket.getAppointmentNo());
        po.setSeqNo(ticket.getSeqNo());
        po.setBizDate(ticket.getBizDate());
        po.setStatus(ticket.getStatus().getCode());
        po.setSkipCount(ticket.getSkipCount());
        po.setCheckinAt(ticket.getCheckinAt());
        po.setQueueAt(ticket.getQueueAt());
        po.setCalledAt(ticket.getCalledAt());
        po.setServiceStartedAt(ticket.getServiceStartedAt());
        po.setServiceEndsAt(ticket.getServiceEndsAt());
        return po;
    }

    /** 同步可变字段到已有 PO（不碰 id/version/审计字段/不可变属性） */
    public void applyToExistingPO(QueueTicket ticket, QueueTicketPO po) {
        po.setStatus(ticket.getStatus().getCode());
        po.setSkipCount(ticket.getSkipCount());
        po.setQueueAt(ticket.getQueueAt());
        po.setCalledAt(ticket.getCalledAt());
        po.setServiceStartedAt(ticket.getServiceStartedAt());
        po.setServiceEndsAt(ticket.getServiceEndsAt());
        // ticketNo / storeId / barberId / memberId / appointmentNo / seqNo 不可变
    }
}
