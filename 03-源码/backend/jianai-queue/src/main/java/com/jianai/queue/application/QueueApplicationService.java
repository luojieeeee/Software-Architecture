package com.jianai.queue.application;

import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.barber.domain.BarberStatus;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.queue.domain.AppointmentQueue;
import com.jianai.queue.domain.QueueBookingGuard;
import com.jianai.queue.domain.QueueStatus;
import com.jianai.queue.domain.QueueTicket;
import com.jianai.queue.domain.QueueTicketRepository;
import com.jianai.queue.dto.CheckinRequest;
import com.jianai.queue.dto.QueueResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class QueueApplicationService implements AppointmentQueue {
    private final QueueTicketRepository tickets;
    private final QueueTicketNoGenerator numbers;
    private final BarberRepository barbers;
    private final QueueBookingGuard bookings;
    private final com.jianai.service.domain.ServiceItemRepository services;
    private final com.jianai.queue.domain.ServiceRecordRepository serviceRecords;
    private final org.springframework.context.ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public java.util.List<com.jianai.queue.domain.ServiceHistoryEntry> serviceHistory(Long requestedStore, java.time.LocalDate date) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        boolean barber = RoleCode.BARBER.name().equals(current.role());
        if (!current.isAdmin() && !barber && !RoleCode.MANAGER.name().equals(current.role())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        Long store = current.isAdmin() ? requestedStore : current.storeId();
        if (!current.isAdmin() && store == null) throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        if (barber && current.barberId() == null) throw new BizException(ErrorCode.FORBIDDEN);
        java.time.LocalDate day = date == null ? java.time.LocalDate.now() : date;
        if (day.isAfter(java.time.LocalDate.now())) throw new BizException(ErrorCode.BAD_REQUEST, "服务记录日期不能晚于今天");
        return serviceRecords.findByDate(store, barber ? current.barberId() : null, day);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueResponse checkin(CheckinRequest request) {
        if (request.getAppointmentNo() != null && !request.getAppointmentNo().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请从预约记录办理到店签到");
        }
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        Long memberId = request.getMemberId();
        if (RoleCode.CUSTOMER.name().equals(current.role())) {
            memberId = requireCustomerMember();
        } else {
            assertStaffScope(request.getStoreId(), request.getBarberId());
        }
        return QueueResponse.from(enqueue(request.getStoreId(), request.getBarberId(), memberId, null));
    }

    /** 预约应用已在同一事务内校验预约归属、状态及签到时间。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public QueueTicket enqueueAppointment(Long storeId, Long barberId, Long memberId, String appointmentNo) {
        return enqueue(storeId, barberId, memberId, appointmentNo);
    }

    private QueueTicket enqueue(Long storeId, Long barberId, Long memberId, String appointmentNo) {
        Barber barber = lockBarber(barberId);
        if (!Objects.equals(storeId, barber.getStoreId()) || barber.getStatus() != BarberStatus.ON_DUTY) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择本店在岗技师");
        }
        if (appointmentNo != null) {
            QueueTicket existing = tickets.findByAppointmentNo(appointmentNo).orElse(null);
            if (existing != null) return existing;
        }
        if (memberId != null) {
            QueueTicket active = tickets.findLatestByMember(memberId)
                    .filter(t -> !t.getStatus().isTerminal()).orElse(null);
            if (active != null) {
                if (appointmentNo == null && active.getAppointmentNo() == null
                        && barberId.equals(active.getBarberId())) {
                    return active;
                }
                throw new BizException(ErrorCode.CONFLICT, "您已有进行中的排队");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        if (appointmentNo == null) bookings.verifyOpen(storeId, barberId, now, now.plusSeconds(1));
        var date = now.toLocalDate();
        int seq = tickets.maxSeqNo(storeId, barberId, date) + 1;
        String number = numbers.generate(numbers.prefixForBarber(barberId), seq);
        try {
            return tickets.save(QueueTicket.create(number, storeId, barberId, memberId, appointmentNo, seq, date));
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.CONFLICT, "已有进行中的排队，请刷新后查看");
        }
    }

    @Transactional(readOnly = true)
    public List<QueueResponse> getQueue(Long storeId) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        Long effectiveStore = storeId;
        Long barberId = null;
        if (current.isStoreScoped() || RoleCode.BARBER.name().equals(current.role())) {
            effectiveStore = current.storeId();
            if (effectiveStore == null) throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED, "账号未绑定门店");
        }
        if (RoleCode.BARBER.name().equals(current.role())) {
            barberId = current.barberId();
            if (barberId == null) throw new BizException(ErrorCode.FORBIDDEN, "账号未绑定技师档案");
        }
        return tickets.findActiveByStore(effectiveStore, barberId).stream()
                .map(QueueResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public QueueResponse getMyTicket() {
        return tickets.findLatestByMember(requireCustomerMember()).map(QueueResponse::from).orElse(null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueResponse call(Long id) {
        QueueTicket ticket = lockStaffTicket(id);
        if (ticket.getStatus() == QueueStatus.WAITING) {
            List<QueueTicket> lane = tickets.findActiveByStore(ticket.getStoreId(), ticket.getBarberId());
            if (lane.stream().anyMatch(t -> t.getStatus() == QueueStatus.SERVING
                    || t.getStatus() == QueueStatus.CALLING)) {
                throw new BizException(ErrorCode.CONFLICT, "该技师还有一位已叫号或服务中的顾客");
            }
            if (lane.isEmpty() || !id.equals(lane.get(0).getId())) {
                throw new BizException(ErrorCode.CONFLICT, "请按顺序呼叫该技师队首的顾客");
            }
            QueueTicketWorkflow.transition(ticket, QueueStatus.CALLING);
        }
        requireState(ticket, QueueStatus.CALLING, "只有等待或已叫号的票可以叫号");
        ticket.setCalledAt(LocalDateTime.now());
        QueueTicket saved = tickets.save(ticket);
        events.publishEvent(new com.jianai.common.event.MemberNotice(saved.getMemberId(),
                "call:" + saved.getId() + ":" + saved.getCalledAt(), "轮到您了",
                "请前往对应技师处，票号 " + saved.getTicketNo(), "queue"));
        return QueueResponse.from(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueResponse skip(Long id) {
        QueueTicket ticket = lockStaffTicket(id);
        requireState(ticket, QueueStatus.CALLING, "请先叫号，再处理未到场的顾客");
        QueueTicketWorkflow.skip(ticket, false);
        if (ticket.getBizDate().isBefore(LocalDateTime.now().toLocalDate()) && ticket.getStatus() == QueueStatus.WAITING) {
            ticket.setStatus(QueueStatus.SKIPPED);
        }
        return QueueResponse.from(tickets.save(ticket));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueResponse startWalkIn(Long id, int minutes) {
        QueueTicket ticket = lockStaffTicket(id);
        assertWalkIn(ticket);
        if (minutes < 1 || minutes > 240) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入 1 到 240 分钟的服务时长");
        }
        QueueResponse response = start(ticket, minutes, null);
        recordService(ticket, null, "现场服务（" + minutes + "分钟）", null);
        return response;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueResponse startWalkInProject(Long id, Long serviceId) {
        QueueTicket ticket = lockStaffTicket(id);
        assertWalkIn(ticket);
        var existing = serviceRecords.findByTicketId(id);
        if (existing != null && (ticket.getStatus() == QueueStatus.SERVING || ticket.getStatus() == QueueStatus.DONE)) {
            if (!Objects.equals(existing.getServiceId(), serviceId)) throw new BizException(ErrorCode.CONFLICT, "服务项目已锁定");
            return QueueResponse.from(ticket);
        }
        com.jianai.service.domain.ServiceItem item = services.findById(serviceId)
                .orElseThrow(() -> new BizException(ErrorCode.SERVICE_NOT_FOUND));
        if (item.getStatus() != com.jianai.service.domain.ServiceStatus.ON_SALE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择在售服务项目");
        }
        QueueResponse response = start(ticket, item.getDurationMinutes(), null);
        bookings.walkInStarted(ticket, item.getId(), item.getName(), item.getPrice().amount());
        recordService(ticket, item.getId(), item.getName(), item.getPrice().amount());
        return response;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueResponse finishWalkIn(Long id) {
        QueueTicket ticket = lockStaffTicket(id);
        assertWalkIn(ticket);
        if (ticket.getStatus() == QueueStatus.DONE) return QueueResponse.from(ticket);
        return finish(ticket);
    }

    /** 调用方持有技师行锁，预约与排队状态在同一事务提交。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void startAppointment(String number, int minutes, LocalDateTime bookedEnd,
                                 Long serviceId, String serviceName, java.math.BigDecimal originalAmount) {
        QueueTicket ticket = findAppointmentTicket(number);
        start(ticket, minutes, bookedEnd);
        recordService(ticket, serviceId, serviceName, originalAmount);
    }

    private void recordService(QueueTicket ticket, Long serviceId, String name, java.math.BigDecimal price) {
        com.jianai.queue.domain.ServiceRecord record = new com.jianai.queue.domain.ServiceRecord();
        record.setTicketId(ticket.getId());
        record.setServiceId(serviceId);
        record.setServiceName(name);
        record.setOriginalAmount(price);
        record.setStartedAt(ticket.getServiceStartedAt());
        serviceRecords.insert(record);
    }

    /** 调用方持有技师行锁。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void finishAppointment(String number) {
        finish(findAppointmentTicket(number));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void finishWalkInTicket(Long ticketId) { finish(findOrThrow(ticketId)); }

    /** 预约取消或爽约时，同事务释放关联票号。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeAppointmentTicket(String number) {
        tickets.findByAppointmentNo(number)
                .filter(t -> t.getStatus() == QueueStatus.WAITING || t.getStatus() == QueueStatus.CALLING)
                .ifPresent(t -> {
                    t.setStatus(QueueStatus.SKIPPED);
                    tickets.save(t);
                });
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void expireTicket(Long id, LocalDateTime now) {
        QueueTicket ticket = lockTicket(id);
        if (ticket.getStatus() == QueueStatus.WAITING && ticket.getBizDate().isBefore(now.toLocalDate())) {
            ticket.setStatus(QueueStatus.SKIPPED);
        } else if (ticket.getStatus() == QueueStatus.CALLING
                && !ticket.getCalledAt().isAfter(now.minusMinutes(10))) {
            QueueTicketWorkflow.skip(ticket, true);
        } else {
            return;
        }
        tickets.save(ticket);
    }

    /** 定时任务持有技师行锁，取最新票号后重新检查完成条件。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean finishIfDue(Long id, LocalDateTime now) {
        QueueTicket ticket = findOrThrow(id);
        if (ticket.getStatus() != QueueStatus.SERVING || ticket.getServiceEndsAt().isAfter(now)) return false;
        finish(ticket);
        return true;
    }

    private QueueResponse start(QueueTicket ticket, int minutes, LocalDateTime bookedEnd) {
        requireState(ticket, QueueStatus.CALLING, "请先按排队顺序叫号");
        if (tickets.findServingByBarber(ticket.getBarberId()).isPresent()) {
            throw new BizException(ErrorCode.CONFLICT, "该技师正在服务");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime end = now.plusMinutes(minutes);
        if (bookedEnd != null && end.isAfter(bookedEnd)) end = bookedEnd;
        if (!now.isBefore(end)) throw new BizException(ErrorCode.CONFLICT, "预约服务时段已结束");
        bookings.verifyOpen(ticket.getStoreId(), ticket.getBarberId(), now, end);
        bookings.verifyServiceWindow(ticket.getBarberId(), ticket.getAppointmentNo(), now, end);
        QueueTicketWorkflow.transition(ticket, QueueStatus.SERVING);
        ticket.setServiceStartedAt(now);
        ticket.setServiceEndsAt(end);
        return QueueResponse.from(tickets.save(ticket));
    }

    private QueueResponse finish(QueueTicket ticket) {
        requireState(ticket, QueueStatus.SERVING, "只有服务中的票可以完成");
        QueueTicketWorkflow.transition(ticket, QueueStatus.DONE);
        LocalDateTime finished = LocalDateTime.now();
        if (ticket.getServiceEndsAt() != null && finished.isAfter(ticket.getServiceEndsAt())) finished = ticket.getServiceEndsAt();
        serviceRecords.finish(ticket.getId(), finished);
        if (ticket.getAppointmentNo() == null) bookings.walkInFinished(ticket);
        return QueueResponse.from(tickets.save(ticket));
    }

    private QueueTicket lockStaffTicket(Long id) {
        QueueTicket ticket = findOrThrow(id);
        assertStaffScope(ticket.getStoreId(), ticket.getBarberId());
        lockBarber(ticket.getBarberId());
        return findOrThrow(id);
    }

    private QueueTicket lockTicket(Long id) {
        QueueTicket ticket = findOrThrow(id);
        lockBarber(ticket.getBarberId());
        return findOrThrow(id);
    }

    private Barber lockBarber(Long barberId) {
        return barbers.findByIdForUpdate(barberId)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
    }

    private QueueTicket findOrThrow(Long id) {
        return tickets.findById(id).orElseThrow(() -> new BizException(ErrorCode.QUEUE_NOT_FOUND));
    }

    private QueueTicket findAppointmentTicket(String number) {
        return tickets.findByAppointmentNo(number)
                .orElseThrow(() -> new BizException(ErrorCode.CONFLICT, "请先办理到店签到"));
    }

    private void requireState(QueueTicket ticket, QueueStatus status, String message) {
        if (ticket.getStatus() != status) throw new BizException(ErrorCode.CONFLICT, message);
    }

    private void assertWalkIn(QueueTicket ticket) {
        if (ticket.getAppointmentNo() != null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请通过关联预约操作");
        }
    }

    private Long requireCustomerMember() {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (!RoleCode.CUSTOMER.name().equals(current.role()) || current.memberId() == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "当前账号未绑定顾客档案");
        }
        return current.memberId();
    }

    private void assertStaffScope(Long storeId, Long barberId) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin()) return;
        boolean barber = RoleCode.BARBER.name().equals(current.role());
        if (!barber && !RoleCode.MANAGER.name().equals(current.role())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作排队号");
        }
        if (!Objects.equals(current.storeId(), storeId)) throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        if (barber && !Objects.equals(current.barberId(), barberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作其他技师的排队号");
        }
    }
}
