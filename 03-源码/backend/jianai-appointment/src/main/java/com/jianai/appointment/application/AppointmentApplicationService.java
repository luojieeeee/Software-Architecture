package com.jianai.appointment.application;

import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentCancelledEvent;
import com.jianai.appointment.domain.AppointmentCreatedEvent;
import com.jianai.appointment.domain.AppointmentQuery;
import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.appointment.domain.AppointmentSlice;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.appointment.domain.payment.PaymentOrder;
import com.jianai.appointment.domain.payment.PaymentOrderRepository;
import com.jianai.appointment.domain.payment.PayType;
import com.jianai.appointment.domain.AppointmentEventPublisher;
import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.PageResult;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.queue.domain.AppointmentQueue;
import com.jianai.queue.domain.QueueTicket;
import com.jianai.queue.domain.QueueTicketRepository;
import com.jianai.service.domain.ServiceItem;
import com.jianai.service.domain.ServiceItemRepository;
import com.jianai.store.domain.Store;
import com.jianai.store.domain.StoreRepository;
import com.jianai.appointment.dto.AppointmentPageQuery;
import com.jianai.appointment.dto.AppointmentResponse;
import com.jianai.appointment.dto.CreateAppointmentRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 预约创建、状态变更和数据范围校验。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppointmentApplicationService {

    private final AppointmentRepository appointmentRepository;
    private final MemberBookingGuard memberBookings;
    private final org.springframework.context.ApplicationEventPublisher applicationEvents;

    private final StoreRepository storeRepository;

    private final BarberRepository barberRepository;

    private final ServiceItemRepository serviceItemRepository;

    private final SlotAvailabilityService availability;

    private final AppointmentEventPublisher eventPublisher;

    private final PaymentOrderRepository paymentOrderRepository;

    private final AppointmentNoGenerator appointmentNoGenerator;
    private final PaymentNoGenerator paymentNoGenerator;
    private final AppointmentQueue queue;
    private final QueueTicketRepository queueTickets;
    private final com.jianai.member.domain.MemberSettlement memberSettlement;
    private final com.jianai.appointment.application.payment.PaymentApplicationService payments;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse create(CreateAppointmentRequest request) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        boolean customer = RoleCode.CUSTOMER.name().equals(current.role());
        Long memberId = customer ? current.memberId() : request.getMemberId();
        if (memberId == null) throw new BizException(ErrorCode.BAD_REQUEST, "预约须指定有效的会员档案");
        if (current.isStoreScoped() && !Objects.equals(current.storeId(), request.getStoreId())) {
            throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        }
        if (RoleCode.BARBER.name().equals(current.role())
                && (!Objects.equals(current.barberId(), request.getBarberId())
                || !Objects.equals(current.storeId(), request.getStoreId()))) {
            throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        }

        Store store = storeRepository.findById(request.getStoreId())
                .orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
        Barber barber = barberRepository.findByIdForUpdate(request.getBarberId())
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        ServiceItem service = serviceItemRepository.findById(request.getServiceId())
                .orElseThrow(() -> new BizException(ErrorCode.SERVICE_NOT_FOUND));
        availability.verifyBookable(store, barber, service, request.getAppointmentDate().atTime(request.getStartTime()));

        LocalDateTime start = request.getAppointmentDate().atTime(request.getStartTime());
        memberBookings.verify(memberId, start, start.plusMinutes(service.getDurationMinutes()));
        java.math.BigDecimal rate = memberSettlement.discountRate(memberId);
        com.jianai.common.domain.Money payable = new com.jianai.common.domain.Money(service.getPrice().amount().multiply(rate));
        Appointment appointment = AppointmentWorkflow.create(
                appointmentNoGenerator.generate(), store.getId(), barber.getId(), memberId, service.getId(),
                request.getAppointmentDate(), request.getStartTime(), service.getDurationMinutes(), payable);
        appointment.setOriginalAmount(service.getPrice().amount());
        appointment.setDiscountRate(rate);
        appointment.setMembershipType(rate.compareTo(java.math.BigDecimal.ONE) < 0 ? 1 : 0);
        appointment.setServiceName(service.getName());
        appointment.setStoreName(store.getName());
        appointment.setBarberName(barber.getName());
        String remark = request.getRemark();
        appointment.setRemark(remark == null || remark.isBlank() ? null : remark.strip());
        Appointment saved = appointmentRepository.save(appointment);
        paymentOrderRepository.save(PaymentOrder.create(
                paymentNoGenerator.generate(), saved.getId(), payable, PayType.MOCK_ONLINE));
        eventPublisher.publishCreated(AppointmentCreatedEvent.of(saved));
        log.info("预约创建成功 no={} barberId={} date={} start={}",
                saved.getAppointmentNo(), saved.getBarberId(), saved.getAppointmentDate(), saved.getStartTime());
        return response(saved);
    }

    @Transactional(readOnly = true)
    public com.jianai.appointment.domain.AvailableSlots rescheduleSlots(Long id, Long barberId, java.time.LocalDate date) {
        Appointment appointment = findOrThrow(id);
        requireReschedulable(appointment);
        Store store = storeRepository.findById(appointment.getStoreId())
                .orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
        Barber barber = barberRepository.findById(barberId)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        return availability.available(store, barber, date, durationOf(appointment), id, true);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse reschedule(Long id, com.jianai.appointment.dto.RescheduleRequest request) {
        Appointment observed = findOrThrow(id);
        requireReschedulable(observed);
        var ids = java.util.stream.Stream.of(observed.getBarberId(), request.barberId()).distinct().sorted().toList();
        for (Long barberId : ids) lockBarber(barberId);
        Appointment appointment = findForUpdate(id);
        requireReschedulable(appointment);
        if (appointment.getVersion() != request.expectedVersion() || !ids.contains(appointment.getBarberId())) {
            throw new BizException(ErrorCode.CONFLICT, "预约已更新，请刷新后再改约");
        }
        if (appointment.getBarberId().equals(request.barberId()) && appointment.getAppointmentDate().equals(request.date())
                && appointment.getStartTime().equals(request.start())) return response(appointment);
        Store store = storeRepository.findById(appointment.getStoreId())
                .orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
        Barber barber = barberRepository.findById(request.barberId())
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        int minutes = durationOf(appointment);
        LocalDateTime start = request.date().atTime(request.start());
        availability.verifyBookable(store, barber, minutes, start, id);
        memberBookings.verify(appointment.getMemberId(), start, start.plusMinutes(minutes), id);
        appointment.setSchedule(barber.getId(), barber.getName(), request.date(),
                start.toLocalTime(), start.plusMinutes(minutes).toLocalTime());
        Appointment saved = appointmentRepository.save(appointment);
        applicationEvents.publishEvent(com.jianai.common.event.MemberNotice.order(saved.getMemberId(),
                "reschedule:" + id + ":" + request.expectedVersion(), "改约成功",
                saved.getAppointmentNo() + " 已改为 " + start.toString().replace('T', ' ') + "，技师 " + barber.getName()));
        return response(saved);
    }

    private void requireReschedulable(Appointment appointment) {
        assertAppointmentScope(appointment);
        if (RoleCode.BARBER.name().equals(CurrentUserHolder.getOrAnonymous().role())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!Integer.valueOf(0).equals(appointment.getOrderSource())
                || (appointment.getStatus() != AppointmentStatus.PENDING && appointment.getStatus() != AppointmentStatus.CONFIRMED)
                || !LocalDateTime.now().isBefore(serviceWindow(appointment).end())
                || queueTickets.findByAppointmentNo(appointment.getAppointmentNo()).isPresent()) {
            throw new BizException(ErrorCode.CONFLICT, "仅未签到且未结束的预约可以改约");
        }
    }

    private static int durationOf(Appointment appointment) {
        WorkingWindow window = serviceWindow(appointment);
        return Math.toIntExact(Duration.between(window.start(), window.end()).toMinutes());
    }

    private void requireOpenWindow(Appointment appointment) {
        WorkingWindow window = serviceWindow(appointment);
        LocalDateTime start = window.start().isBefore(LocalDateTime.now()) ? LocalDateTime.now() : window.start();
        if (start.isBefore(window.end()) && appointmentRepository.hasClosure(appointment.getStoreId(), appointment.getBarberId(), start, window.end())) {
            throw new BizException(ErrorCode.CONFLICT, "预约时段存在停业或请假，请联系门店改约");
        }
    }

    /**
     * 查询预约详情。
     *
     * <p><b>数据级过滤（RBAC 第 ③ 层）：</b>店长只能看本店预约。
     * 直接按 ID 取到记录后比对门店，避免「猜 ID 遍历他人数据」。
     */
    @Transactional(readOnly = true)
    public AppointmentResponse getById(Long id) {
        Appointment appointment = findOrThrow(id);
        assertAppointmentScope(appointment);
        return response(appointment);
    }

    /** 按单号查询（顾客报单号场景） */
    @Transactional(readOnly = true)
    public AppointmentResponse getByNo(String appointmentNo) {
        Appointment appointment = appointmentRepository.findByAppointmentNo(appointmentNo)
                .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
        assertAppointmentScope(appointment);
        return response(appointment);
    }

    /**
     * 分页查询（管理端）。
     *
     * <p><b>数据级过滤（RBAC 第 ③ 层，NFR-07）：</b>店长的数据范围是
     * {@code STORE}，此时<b>无视请求参数里的 storeId</b>，强制改写为
     * Token 中携带的门店。这是服务端强制过滤 —— 前端传任何值都绕不过，
     * 因为判断依据来自签名过的 JWT 而非请求体。
     */
    @Transactional(readOnly = true)
    public PageResult<AppointmentResponse> page(AppointmentPageQuery query) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        Long storeId = applyStoreScope(query.getStoreId());
        Long barberId = query.getBarberId();
        Long memberId = query.getMemberId();

        // SELF 范围同样必须落实到查询条件，不能只靠前端隐藏入口。
        if (RoleCode.CUSTOMER.name().equals(current.role())) {
            memberId = current.memberId();
            if (memberId == null) throw new BizException(ErrorCode.FORBIDDEN, "账号未绑定顾客档案");
        } else if (RoleCode.BARBER.name().equals(current.role())) {
            if (current.storeId() == null) {
                throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED, "技师账号未绑定门店");
            }
            storeId = current.storeId();
            barberId = current.barberId();
            if (barberId == null) throw new BizException(ErrorCode.FORBIDDEN, "账号未绑定技师档案");
        }

        AppointmentSlice slice = appointmentRepository.findByPage(
                (int) query.getCurrent(),
                (int) query.getSize(),
                new AppointmentQuery(storeId, barberId, memberId,
                        query.getDateFrom(), query.getDateTo(),
                        query.getStatus(), query.getKeyword(), query.getHistory()));
        List<AppointmentResponse> records = responses(slice.content());
        return PageResult.of(slice.total(), query.getCurrent(), query.getSize(), records);
    }

    /** 查询「我的预约」（顾客端） */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> listMyAppointments(Long memberId) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        Long effectiveMemberId = RoleCode.CUSTOMER.name().equals(current.role())
                ? current.memberId() : memberId;
        return responses(appointmentRepository.findByMemberId(effectiveMemberId, 100));
    }

    // ==================== 状态迁移用例（C2） ====================

    @Transactional
    public AppointmentResponse confirm(Long id) {
        Appointment appointment = findForUpdate(id);
        assertAppointmentScope(appointment);
        if (appointment.getStatus() == AppointmentStatus.CONFIRMED) return response(appointment);
        if (!LocalDateTime.now().isBefore(serviceWindow(appointment).end())) {
            throw new BizException(ErrorCode.CONFLICT, "该预约时段已结束");
        }
        AppointmentWorkflow.transition(appointment, AppointmentStatus.CONFIRMED);
        Appointment saved = appointmentRepository.save(appointment);
        applicationEvents.publishEvent(com.jianai.common.event.MemberNotice.order(saved.getMemberId(),
                "confirmed:" + id, "预约已确认", saved.getAppointmentNo() + " " + saved.getAppointmentDate() + " " + saved.getStartTime()));
        return response(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse cancel(Long id, String reason) {
        Appointment appointment = lockForQueue(id);
        assertAppointmentScope(appointment);
        return response(cancelAndPublish(appointment, reason));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QueueTicket checkin(Long id) {
        Appointment appointment = lockForQueue(id);
        assertAppointmentScope(appointment);
        QueueTicket existing = queueTickets.findByAppointmentNo(appointment.getAppointmentNo()).orElse(null);
        if (existing != null) return existing;
        requireArrivalWindow(appointment);
        requireOpenWindow(appointment);
        return queue.enqueueAppointment(appointment.getStoreId(), appointment.getBarberId(),
                appointment.getMemberId(), appointment.getAppointmentNo());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse startService(Long id) {
        Appointment appointment = lockForQueue(id);
        assertAppointmentScope(appointment);
        transition(appointment, AppointmentStatus.IN_SERVICE);
        WorkingWindow booked = serviceWindow(appointment);
        int minutes = Math.toIntExact(Duration.between(booked.start(), booked.end()).toMinutes());
        queue.startAppointment(appointment.getAppointmentNo(), minutes, booked.end(),
                appointment.getServiceId(), appointment.getServiceName(), appointment.getOriginalAmount());
        return response(appointmentRepository.save(appointment));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse complete(Long id) {
        Appointment appointment = lockForQueue(id);
        assertAppointmentScope(appointment);
        if (Integer.valueOf(1).equals(appointment.getOrderSource())) {
            queue.finishWalkInTicket(appointment.getTicketId());
            return response(findForUpdate(id));
        }
        transition(appointment, completionStatus(appointment));
        queue.finishAppointment(appointment.getAppointmentNo());
        applicationEvents.publishEvent(new com.jianai.common.event.ReportFactsChangedEvent(appointment.getAppointmentDate()));
        return response(appointmentRepository.save(appointment));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void finishDueService(Long ticketId, Long barberId, LocalDateTime now) {
        lockBarber(barberId);
        QueueTicket ticket = queueTickets.findById(ticketId).orElse(null);
        if (ticket == null || !queue.finishIfDue(ticketId, now)) return;
        if (ticket.getAppointmentNo() != null) {
            Appointment found = appointmentRepository.findByAppointmentNo(ticket.getAppointmentNo())
                    .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
            Appointment appointment = findForUpdate(found.getId());
            transition(appointment, completionStatus(appointment));
            appointmentRepository.save(appointment);
            applicationEvents.publishEvent(new com.jianai.common.event.ReportFactsChangedEvent(appointment.getAppointmentDate()));
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse markNoShow(Long id) {
        Appointment appointment = lockForQueue(id);
        assertAppointmentScope(appointment);
        return response(markNoShow(appointment));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelExpiredUnpaid(Long id, LocalDateTime threshold) {
        Appointment appointment = lockForQueue(id);
        if (appointment.getStatus() != AppointmentStatus.PENDING || !appointment.getCreatedAt().isBefore(threshold)) return;
        boolean unpaid = paymentOrderRepository.findByAppointmentId(id)
                .map(payment -> payment.getStatus().isPayable())
                .orElse(true);
        boolean payAtStore = paymentOrderRepository.findByAppointmentId(id)
                .map(payment -> payment.getPayType() == PayType.CASH).orElse(false);
        if (unpaid && !payAtStore) cancelAndPublish(appointment, "超时未支付，系统自动取消");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markExpiredNoShow(Long id, LocalDateTime threshold) {
        Appointment appointment = lockForQueue(id);
        if (appointment.getStatus() != AppointmentStatus.PENDING && appointment.getStatus() != AppointmentStatus.CONFIRMED) return;
        WorkingWindow window = serviceWindow(appointment);
        LocalDateTime now = threshold.plusMinutes(30);
        if (now.isBefore(window.start().plusMinutes(30)) && now.isBefore(window.end())) return;
        boolean checkedIn = queueTickets.findByAppointmentNo(appointment.getAppointmentNo())
                .map(t -> !t.getStatus().isTerminal()).orElse(false);
        if (!checkedIn) markNoShow(appointment);
    }

    private Appointment markNoShow(Appointment appointment) {
        transition(appointment, AppointmentStatus.NO_SHOW);
        payments.closeForAppointment(appointment);
        queue.closeAppointmentTicket(appointment.getAppointmentNo());
        applicationEvents.publishEvent(new com.jianai.common.event.ReportFactsChangedEvent(appointment.getAppointmentDate()));
        return appointmentRepository.save(appointment);
    }

    private Appointment lockForQueue(Long id) {
        Appointment found = findOrThrow(id);
        lockBarber(found.getBarberId());
        Appointment latest = findForUpdate(id);
        if (!found.getBarberId().equals(latest.getBarberId())) {
            throw new BizException(ErrorCode.CONFLICT, "预约技师已变更，请刷新重试");
        }
        return latest;
    }

    private void lockBarber(Long barberId) {
        barberRepository.findByIdForUpdate(barberId)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
    }

    private static void transition(Appointment appointment, AppointmentStatus target) {
        try {
            AppointmentWorkflow.transition(appointment, target);
        } catch (IllegalStateException e) {
            throw new BizException(ErrorCode.APPOINTMENT_ILLEGAL_STATE, e.getMessage());
        }
    }

    private static WorkingWindow serviceWindow(Appointment appointment) {
        return WorkingWindow.of(appointment.getAppointmentDate(), appointment.getStartTime(), appointment.getEndTime());
    }

    private static void requireArrivalWindow(Appointment appointment) {
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BizException(ErrorCode.APPOINTMENT_ILLEGAL_STATE, "预约确认后方可签到");
        }
        LocalDateTime now = LocalDateTime.now();
        WorkingWindow window = serviceWindow(appointment);
        if (now.isBefore(window.start().minusMinutes(15)) || !now.isBefore(window.end())
                || !now.isBefore(window.start().plusMinutes(30))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请在预约开始前 15 分钟至开始后 30 分钟内签到，且须在预约结束前");
        }
    }

    private Appointment cancelAndPublish(Appointment appointment, String reason) {
        AppointmentCancelledEvent event;
        try {
            event = AppointmentWorkflow.cancel(appointment, reason);
        } catch (IllegalStateException e) {
            throw new BizException(ErrorCode.APPOINTMENT_ILLEGAL_STATE, e.getMessage());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, e.getMessage());
        }
        payments.closeForAppointment(appointment);
        Appointment saved = appointmentRepository.save(appointment);
        queue.closeAppointmentTicket(appointment.getAppointmentNo());
        eventPublisher.publishCancelled(event);
        applicationEvents.publishEvent(com.jianai.common.event.MemberNotice.order(saved.getMemberId(),
                "cancelled:" + saved.getId(), "预约已取消", saved.getAppointmentNo() + " " + reason));
        return saved;
    }

    private AppointmentStatus completionStatus(Appointment appointment) {
        boolean paid = paymentOrderRepository.findByAppointmentId(appointment.getId())
                .map(order -> order.getStatus() == com.jianai.appointment.domain.payment.PaymentStatus.PAID)
                .orElse(false);
        return paid ? AppointmentStatus.COMPLETED : AppointmentStatus.AWAITING_PAYMENT;
    }

    private AppointmentResponse response(Appointment appointment) {
        return responses(List.of(appointment)).get(0);
    }

    private List<AppointmentResponse> responses(List<Appointment> appointments) {
        java.util.Map<Long, com.jianai.appointment.domain.AppointmentSummary> summaries = appointmentRepository
                .findSummaries(appointments.stream().map(Appointment::getId).toList()).stream()
                .collect(java.util.stream.Collectors.toMap(com.jianai.appointment.domain.AppointmentSummary::getAppointmentId,
                        java.util.function.Function.identity()));
        return appointments.stream().map(appointment -> {
            AppointmentResponse result = AppointmentResponse.from(appointment);
            var summary = summaries.get(appointment.getId());
            if (summary != null) result.attach(summary);
            return result;
        }).toList();
    }

    private Appointment findForUpdate(Long id) {
        return appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
    }

    // ==================== 私有 ====================

    private Appointment findOrThrow(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
    }

    // ==================== 数据级过滤（RBAC 第 ③ 层） ====================

    /**
     * 按当前登录人的数据范围改写门店过滤条件。
     *
     * <table>
     *   <tr><th>数据范围</th><th>行为</th></tr>
     *   <tr><td>ALL（admin）</td><td>用请求里的 storeId，可查任意门店</td></tr>
     *   <tr><td>STORE（店长）</td><td>强制改为 Token 中的门店，忽略请求参数</td></tr>
     *   <tr><td>SELF（技师/顾客）</td><td>不过滤门店（其可见性由 memberId/barberId 决定）</td></tr>
     * </table>
     *
     * <p>未登录时不改写（此时接口级权限已在前一层拦截）。
     */
    private Long applyStoreScope(Long requestedStoreId) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isStoreScoped()) {
            if (current.storeId() == null) {
                throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED, "账号未绑定门店");
            }
            return current.storeId();
        }
        return requestedStoreId;
    }

    /**
     * 断言当前登录人可以读取或操作指定预约。
     *
     * <p>所有单条查询和状态迁移都必须调用，避免只保护详情接口，
     * 却仍能经 confirm/cancel 等端点越权修改他店或他人的预约。
     * MVP 中系统用户 ID 同时作为技师/会员 ID 使用。
     */
    private void assertAppointmentScope(Appointment appointment) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin()) {
            return;
        }

        boolean manager = RoleCode.MANAGER.name().equals(current.role());
        boolean barber = RoleCode.BARBER.name().equals(current.role());
        boolean customer = RoleCode.CUSTOMER.name().equals(current.role());
        if (!manager && !barber && !customer) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        if ((manager || barber) && current.storeId() == null) {
            throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED, "账号未绑定门店");
        }
        if ((manager || barber) && !current.storeId().equals(appointment.getStoreId())) {
            log.warn("越权访问拦截：userId={} 尝试访问门店 {} 的预约（所属门店 {}）",
                    current.userId(), appointment.getStoreId(), current.storeId());
            throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        }
        if (barber && !Objects.equals(current.barberId(), appointment.getBarberId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作其他技师的预约");
        }
        if (customer && !Objects.equals(current.memberId(), appointment.getMemberId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作他人的预约");
        }
    }

}
