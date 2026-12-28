package com.jianai.appointment.application.payment;

import com.jianai.appointment.application.AppointmentWorkflow;
import com.jianai.common.event.MemberNotice;
import com.jianai.common.event.TenderRecorded;
import com.jianai.appointment.domain.*;
import com.jianai.appointment.domain.payment.*;
import com.jianai.appointment.dto.PaymentResponse;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.member.domain.MemberSettlement;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 支付、账户入账、消费凭证与订单结算在同一本地事务提交。 */
@Service
@RequiredArgsConstructor
public class PaymentApplicationService {
    private final PaymentOrderRepository paymentOrderRepository;
    private final AppointmentRepository appointmentRepository;
    private final PaymentGateway paymentGateway;
    private final MemberSettlement memberSettlement;
    private final org.springframework.context.ApplicationEventPublisher applicationEvents;

    @Transactional(readOnly = true)
    public PaymentResponse getByAppointment(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
        assertPayScope(appointment);
        return response(findByAppointment(appointmentId), appointment);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentResponse pay(Long paymentId) {
        return pay(paymentId, PayType.MOCK_ONLINE.getCode());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentResponse pay(Long paymentId, Integer payType) {
        Appointment appointment = lockAppointment(findOrThrow(paymentId).getAppointmentId());
        assertPayScope(appointment);
        PaymentOrder order = findOrThrow(paymentId);
        if (order.getStatus() == PaymentStatus.PAID) return response(order, appointment);
        assertPayable(appointment, order);
        PayType selected = PayType.fromCode(payType);
        boolean customer = RoleCode.CUSTOMER.name().equals(CurrentUserHolder.getOrAnonymous().role());
        if (!customer && selected != PayType.CASH) {
            throw new BizException(ErrorCode.FORBIDDEN, "门店收款请确认到店付款，线上及余额支付由顾客本人完成");
        }
        if (selected == PayType.BALANCE && !memberSettlement.isSuperMember(appointment.getMemberId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "储值办卡后可使用余额支付");
        }
        order.setPayType(selected);
        if (selected == PayType.CASH && customer) {
            paymentOrderRepository.save(order);
            confirmPending(appointment);
            return response(order, appointment);
        }
        boolean success = selected != PayType.MOCK_ONLINE
                || paymentGateway.pay(order.getPaymentNo(), order.getAmount()).success();
        recordResult(appointment, order, success);
        return response(order, appointment);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentResponse refund(Long paymentId) {
        Appointment appointment = lockAppointment(findOrThrow(paymentId).getAppointmentId());
        assertManageScope(appointment);
        if (appointment.getStatus() == AppointmentStatus.PENDING || appointment.getStatus() == AppointmentStatus.CONFIRMED
                || appointment.getStatus() == AppointmentStatus.IN_SERVICE) {
            throw new BizException(ErrorCode.CONFLICT, "服务前请取消预约办理退款，服务中请先结束服务");
        }
        PaymentOrder order = findOrThrow(paymentId);
        refundPaid(appointment, order);
        applicationEvents.publishEvent(new com.jianai.common.event.ReportFactsChangedEvent(appointment.getAppointmentDate()));
        return response(order, appointment);
    }

    /** 预约取消及爽约共用，同事务全额原路退回，未支付则关单。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeForAppointment(Appointment appointment) {
        PaymentOrder order = findByAppointment(appointment.getId());
        if (order.getStatus() == PaymentStatus.PAID) {
            refundPaid(appointment, order);
        } else if (order.getStatus().isPayable()) {
            order.setStatus(PaymentStatus.CLOSED);
            paymentOrderRepository.save(order);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void callback(Long appointmentId, boolean success) {
        Appointment appointment = lockAppointment(appointmentId);
        PaymentOrder order = findByAppointment(appointmentId);
        if (order.getStatus() == PaymentStatus.PAID || order.getStatus() == PaymentStatus.REFUNDED
                || order.getStatus() == PaymentStatus.CLOSED) return;
        assertPayable(appointment, order);
        if (order.getPayType() != PayType.MOCK_ONLINE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该方式须通过支付或门店收款入口确认");
        }
        recordResult(appointment, order, success);
    }

    private void recordResult(Appointment appointment, PaymentOrder order, boolean success) {
        if (success) {
            memberSettlement.settle(appointment.getMemberId(), order.getPaymentNo(), appointment.getAppointmentNo(),
                    appointment.getStoreId(), appointment.getServiceName(), order.getPayType().getCode(), order.getAmount().amount());
            recordTender(appointment, order, 1);
            order.setPaidAt(LocalDateTime.now());
            order.setStatus(PaymentStatus.PAID);
            confirmPending(appointment);
            if (appointment.getStatus() == AppointmentStatus.AWAITING_PAYMENT) {
                AppointmentWorkflow.transition(appointment, AppointmentStatus.COMPLETED);
                appointmentRepository.save(appointment);
                applicationEvents.publishEvent(new com.jianai.common.event.ReportFactsChangedEvent(appointment.getAppointmentDate()));
            }
        } else {
            order.setStatus(PaymentStatus.FAILED);
        }
        paymentOrderRepository.save(order);
    }

    private void refundPaid(Appointment appointment, PaymentOrder order) {
        if (order.getStatus() == PaymentStatus.REFUNDED) return;
        if (order.getStatus() != PaymentStatus.PAID) throw new BizException(ErrorCode.CONFLICT, "仅已支付订单可退款");
        if (order.getPayType() == PayType.MOCK_ONLINE
                && !paymentGateway.refund(order.getPaymentNo(), order.getAmount()).success()) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "退款渠道调用失败");
        }
        memberSettlement.refund(order.getPaymentNo());
        recordTender(appointment, order, 2);
        order.setStatus(PaymentStatus.REFUNDED);
        applicationEvents.publishEvent(MemberNotice.order(appointment.getMemberId(), "refund:" + order.getPaymentNo(),
                "退款已处理", appointment.getAppointmentNo() + " 已退款 ¥" + order.getAmount().amount()));
        order.setRefundAmount(order.getAmount());
        paymentOrderRepository.save(order);
    }

    private void recordTender(Appointment appointment, PaymentOrder order, int action) {
        applicationEvents.publishEvent(new TenderRecorded(appointment.getStoreId(), order.getPaymentNo(),
                order.getPayType().getCode(), action, order.getAmount().amount(), CurrentUserHolder.getOrAnonymous().userId()));
    }

    private PaymentResponse response(PaymentOrder order, Appointment appointment) {
        PaymentResponse result = PaymentResponse.from(order);
        boolean customer = RoleCode.CUSTOMER.name().equals(CurrentUserHolder.getOrAnonymous().role());
        result.availablePayTypes = customer
                ? (memberSettlement.isSuperMember(appointment.getMemberId()) ? List.of(1, 2, 3) : List.of(2, 3))
                : List.of(3);
        return result;
    }

    private void confirmPending(Appointment appointment) {
        if (appointment.getStatus() == AppointmentStatus.PENDING) {
            AppointmentWorkflow.transition(appointment, AppointmentStatus.CONFIRMED);
            appointmentRepository.save(appointment);
            applicationEvents.publishEvent(MemberNotice.order(appointment.getMemberId(), "confirmed:" + appointment.getId(),
                    "预约已确认", appointment.getAppointmentNo() + " " + appointment.getAppointmentDate() + " " + appointment.getStartTime()));
        }
    }

    private void assertPayable(Appointment appointment, PaymentOrder order) {
        if (appointment.getStatus() == AppointmentStatus.PENDING || appointment.getStatus() == AppointmentStatus.CONFIRMED) {
            LocalDateTime start = appointment.getAppointmentDate().atTime(appointment.getStartTime());
            LocalDateTime end = appointment.getAppointmentDate().atTime(appointment.getEndTime());
            if (!end.isAfter(start)) end = end.plusDays(1);
            if (appointmentRepository.hasClosure(appointment.getStoreId(), appointment.getBarberId(), start, end)) {
                throw new BizException(ErrorCode.CONFLICT, "预约时段存在停业或请假，请先改约");
            }
            LocalDateTime deadline = end.isBefore(start.plusMinutes(30)) ? end : start.plusMinutes(30);
            if (!LocalDateTime.now().isBefore(deadline) && !appointmentRepository.hasActiveCheckin(appointment.getAppointmentNo())) {
                throw new BizException(ErrorCode.CONFLICT, "预约已超过签到时限，请重新预约");
            }
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELED || appointment.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new BizException(ErrorCode.CONFLICT, "已取消或爽约的预约已关闭支付");
        }
        if (!order.getStatus().isPayable()) throw new BizException(ErrorCode.CONFLICT, "支付单当前状态不允许支付");
    }

    private Appointment lockAppointment(Long id) {
        return appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BizException(ErrorCode.APPOINTMENT_NOT_FOUND));
    }

    private PaymentOrder findOrThrow(Long id) {
        return paymentOrderRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "支付单不存在"));
    }

    private PaymentOrder findByAppointment(Long id) {
        return paymentOrderRepository.findByAppointmentId(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "支付单不存在"));
    }

    private void assertPayScope(Appointment appointment) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin()) return;
        if (RoleCode.MANAGER.name().equals(current.role()) && current.storeId() != null
                && Objects.equals(current.storeId(), appointment.getStoreId())) return;
        if (RoleCode.CUSTOMER.name().equals(current.role()) && current.memberId() != null
                && Objects.equals(current.memberId(), appointment.getMemberId())) return;
        throw new BizException(ErrorCode.FORBIDDEN, "无权操作该支付单");
    }

    private void assertManageScope(Appointment appointment) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin()) return;
        if (RoleCode.MANAGER.name().equals(current.role()) && current.storeId() != null
                && Objects.equals(current.storeId(), appointment.getStoreId())) return;
        throw new BizException(ErrorCode.FORBIDDEN, "仅管理员或所属门店店长可退款");
    }
}
