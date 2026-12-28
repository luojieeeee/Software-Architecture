package com.jianai.queue.infrastructure.persistence;

import com.jianai.barber.domain.BarberServiceOccupancy;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.queue.domain.QueueStatus;
import com.jianai.queue.domain.QueueTicket;
import com.jianai.queue.domain.QueueTicketRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.Optional;

@Repository
public class QueueTicketRepositoryImpl implements QueueTicketRepository, BarberServiceOccupancy {

    private final QueueTicketMapper mapper;

    private final QueueTicketPOAssembler assembler;

    public QueueTicketRepositoryImpl(QueueTicketMapper mapper,
                                    QueueTicketPOAssembler assembler) {
        this.mapper = mapper;
        this.assembler = assembler;
    }

    @Override
    public QueueTicket save(QueueTicket ticket) {
        if (ticket.getId() == null) {
            return insert(ticket);
        }
        return update(ticket);
    }

    @Override
    public Optional<QueueTicket> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<QueueTicket> findByAppointmentNo(String appointmentNo) {
        if (appointmentNo == null || appointmentNo.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<QueueTicketPO> wrapper = new LambdaQueryWrapper<QueueTicketPO>()
                .eq(QueueTicketPO::getAppointmentNo, appointmentNo.trim());
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(wrapper)));
    }

    @Override
    public Optional<QueueTicket> findLatestByMember(Long memberId) {
        LambdaQueryWrapper<QueueTicketPO> query = new LambdaQueryWrapper<QueueTicketPO>()
                .eq(QueueTicketPO::getMemberId, memberId);
        return first(query.isNotNull(QueueTicketPO::getActiveMemberId))
                .or(() -> first(new LambdaQueryWrapper<QueueTicketPO>()
                        .eq(QueueTicketPO::getMemberId, memberId).orderByDesc(QueueTicketPO::getId)));
    }

    @Override
    public Set<Long> servingBarberIds(Collection<Long> barberIds) {
        if (barberIds.isEmpty()) return Set.of();
        return mapper.selectList(new LambdaQueryWrapper<QueueTicketPO>()
                        .select(QueueTicketPO::getBarberId)
                        .in(QueueTicketPO::getBarberId, barberIds)
                        .eq(QueueTicketPO::getStatus, QueueStatus.SERVING.getCode()))
                .stream().map(QueueTicketPO::getBarberId).collect(Collectors.toSet());
    }

    @Override
    public Optional<QueueTicket> findServingByBarber(Long barberId) {
        return first(new LambdaQueryWrapper<QueueTicketPO>()
                .eq(QueueTicketPO::getBarberId, barberId)
                .eq(QueueTicketPO::getStatus, QueueStatus.SERVING.getCode()));
    }

    @Override
    public List<QueueTicket> findActiveByStore(Long storeId, Long barberId) {
        LambdaQueryWrapper<QueueTicketPO> query = new LambdaQueryWrapper<QueueTicketPO>()
                .isNotNull(QueueTicketPO::getQueueAt)
                .in(QueueTicketPO::getStatus, QueueStatus.WAITING.getCode(), QueueStatus.CALLING.getCode(),
                        QueueStatus.SERVING.getCode())
                .eq(storeId != null, QueueTicketPO::getStoreId, storeId)
                .eq(barberId != null, QueueTicketPO::getBarberId, barberId)
                .and(q -> q.ne(QueueTicketPO::getStatus, QueueStatus.WAITING.getCode())
                        .or().eq(QueueTicketPO::getBizDate, LocalDate.now()))
                .orderByAsc(QueueTicketPO::getQueueAt, QueueTicketPO::getId);
        return list(query);
    }

    @Override
    public List<QueueTicket> findDueServices(LocalDateTime now) {
        return list(new LambdaQueryWrapper<QueueTicketPO>()
                .eq(QueueTicketPO::getStatus, QueueStatus.SERVING.getCode())
                .le(QueueTicketPO::getServiceEndsAt, now));
    }

    @Override
    public List<QueueTicket> findExpiredWaitingOrCalled(LocalDateTime now) {
        return list(new LambdaQueryWrapper<QueueTicketPO>()
                .and(q -> q.eq(QueueTicketPO::getStatus, QueueStatus.WAITING.getCode())
                        .lt(QueueTicketPO::getBizDate, now.toLocalDate())
                        .or(c -> c.eq(QueueTicketPO::getStatus, QueueStatus.CALLING.getCode())
                                .le(QueueTicketPO::getCalledAt, now.minusMinutes(10)))));
    }

    @Override
    public int maxSeqNo(Long storeId, Long barberId, LocalDate date) {
        QueueTicketPO latest = mapper.selectOne(new LambdaQueryWrapper<QueueTicketPO>()
                .select(QueueTicketPO::getSeqNo)
                .eq(QueueTicketPO::getStoreId, storeId)
                .eq(QueueTicketPO::getBarberId, barberId)
                .eq(QueueTicketPO::getBizDate, date)
                .orderByDesc(QueueTicketPO::getSeqNo).last("LIMIT 1"));
        return latest == null ? 0 : latest.getSeqNo();
    }

    private Optional<QueueTicket> first(LambdaQueryWrapper<QueueTicketPO> query) {
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(query.last("LIMIT 1"))));
    }

    private List<QueueTicket> list(LambdaQueryWrapper<QueueTicketPO> query) {
        return mapper.selectList(query).stream().map(assembler::toDomain).toList();
    }

    // ==================== 私有 ====================

    private QueueTicket insert(QueueTicket ticket) {
        QueueTicketPO po = assembler.toNewPO(ticket);
        mapper.insert(po);
        ticket.assignId(po.getId());
        return ticket;
    }

    private QueueTicket update(QueueTicket ticket) {
        QueueTicketPO existing = mapper.selectById(ticket.getId());
        if (existing == null) {
            throw new BizException(ErrorCode.QUEUE_NOT_FOUND);
        }
        assembler.applyToExistingPO(ticket, existing);
        existing.setVersion(ticket.getVersion());
        int affected = mapper.updateById(existing);
        if (affected == 0) {
            // version 不匹配：他人在本事务期间改了同一票号（并发叫号/跳过）
            throw new BizException(ErrorCode.CONFLICT, "排队号已被他人操作，请刷新后重试");
        }
        return ticket;
    }
}
