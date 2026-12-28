package com.jianai.appointment.application;

import com.jianai.appointment.domain.*;
import com.jianai.appointment.domain.payment.*;
import com.jianai.appointment.dto.AppointmentResponse;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.common.domain.Money;
import com.jianai.common.exception.*;
import com.jianai.common.security.*;
import com.jianai.member.domain.MemberSettlement;
import com.jianai.queue.domain.*;
import com.jianai.store.domain.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalkInOrderService {
    private final AppointmentRepository orders;
    private final PaymentOrderRepository payments;
    private final AppointmentNoGenerator numbers;
    private final PaymentNoGenerator paymentNumbers;
    private final MemberSettlement members;
    private final MemberBookingGuard memberBookings;
    private final StoreRepository stores;
    private final BarberRepository barbers;
    private final QueueTicketRepository tickets;
    private final ServiceRecordRepository records;
    private final ApplicationEventPublisher events;

    /** 开服事务内生成统一服务单和待支付单，票号保持现场队列语义。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void started(QueueTicket ticket, Long serviceId, String name, BigDecimal price) {
        create(ticket, serviceId, name, price, false);
    }

    private Appointment create(QueueTicket ticket, Long serviceId, String name, BigDecimal price, boolean historical) {
        Appointment existing = orders.findByTicketId(ticket.getId()).orElse(null);
        if (existing != null) return existing;
        if (price == null || price.signum() <= 0 || serviceId == null) {
            throw new BizException(ErrorCode.CONFLICT, "该历史服务缺少项目或价格快照，请先核对原始记录");
        }
        if (!historical) memberBookings.verify(ticket.getMemberId(), ticket.getServiceStartedAt(), ticket.getServiceEndsAt());
        var store = stores.findById(ticket.getStoreId()).orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
        var barber = barbers.findById(ticket.getBarberId()).orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        BigDecimal rate = historical || ticket.getMemberId() == null ? BigDecimal.ONE : members.discountRate(ticket.getMemberId());
        LocalDateTime start = ticket.getServiceStartedAt();
        LocalDateTime end = ticket.getServiceEndsAt();
        Appointment order = Appointment.restore(null, numbers.generate(), ticket.getStoreId(), ticket.getBarberId(),
                ticket.getMemberId(), serviceId, start.toLocalDate(), start.toLocalTime(), end.toLocalTime(),
                ticket.getStatus() == QueueStatus.DONE ? AppointmentStatus.AWAITING_PAYMENT : AppointmentStatus.IN_SERVICE,
                new Money(price.multiply(rate)), null, 0, null, null);
        order.setOrderSource(1);
        order.setTicketId(ticket.getId());
        order.setOriginalAmount(price);
        order.setDiscountRate(rate);
        order.setMembershipType(rate.compareTo(BigDecimal.ONE) < 0 ? 1 : 0);
        order.setServiceName(name);
        order.setStoreName(store.getName());
        order.setBarberName(barber.getName());
        if (ticket.getMemberId() == null) order.setReviewToken(UUID.randomUUID().toString().replace("-", ""));
        orders.save(order);
        payments.save(PaymentOrder.create(paymentNumbers.generate(), order.getId(), order.getPayAmount(), PayType.CASH));
        return order;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void finished(QueueTicket ticket) {
        Appointment found = orders.findByTicketId(ticket.getId()).orElse(null);
        if (found == null) return; // 迁移前仅登记的历史服务由门店核对后补建结算。
        Appointment order = orders.findByIdForUpdate(found.getId()).orElseThrow();
        if (order.getStatus() != AppointmentStatus.IN_SERVICE) return;
        boolean paid = payments.findByAppointmentId(order.getId()).map(p -> p.getStatus() == PaymentStatus.PAID).orElse(false);
        AppointmentWorkflow.transition(order, paid ? AppointmentStatus.COMPLETED : AppointmentStatus.AWAITING_PAYMENT);
        orders.save(order);
        events.publishEvent(new com.jianai.common.event.ReportFactsChangedEvent(order.getAppointmentDate()));
    }

    /** 历史现场服务保留当时原价，明确创建待支付单。 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse restoreSettlement(Long ticketId) {
        QueueTicket ticket = tickets.findById(ticketId).orElseThrow(() -> new BizException(ErrorCode.QUEUE_NOT_FOUND));
        CurrentUser user = CurrentUserHolder.getOrAnonymous();
        if (!user.isAdmin() && !(RoleCode.MANAGER.name().equals(user.role()) && Objects.equals(user.storeId(), ticket.getStoreId()))) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅所属门店店长或管理员可补建结算");
        }
        barbers.findByIdForUpdate(ticket.getBarberId()).orElseThrow();
        ticket = tickets.findById(ticketId).orElseThrow();
        if (ticket.getAppointmentNo() != null || (ticket.getStatus() != QueueStatus.SERVING && ticket.getStatus() != QueueStatus.DONE)) {
            throw new BizException(ErrorCode.CONFLICT, "请选择已开服的现场服务记录");
        }
        ServiceRecord record = records.findByTicketId(ticketId);
        if (record == null) throw new BizException(ErrorCode.NOT_FOUND, "服务记录不存在");
        if (ticket.getServiceStartedAt() == null) ticket.setServiceStartedAt(record.getStartedAt());
        if (ticket.getServiceEndsAt() == null) ticket.setServiceEndsAt(record.getFinishedAt());
        if (ticket.getServiceStartedAt() == null || ticket.getServiceEndsAt() == null
                || !ticket.getServiceStartedAt().isBefore(ticket.getServiceEndsAt())) {
            throw new BizException(ErrorCode.CONFLICT, "历史服务起止时间不完整，请核对原始记录");
        }
        return AppointmentResponse.from(create(ticket, record.getServiceId(), record.getServiceName(), record.getOriginalAmount(), true));
    }
}
