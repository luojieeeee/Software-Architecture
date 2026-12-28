package com.jianai.appointment.infrastructure.persistence;

import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.common.domain.Money;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Appointment 领域对象 ⇄ AppointmentPO 转换器。
 *
 * <p>状态码未知时按「已取消」处理：脏数据宁可当作不可用，也不能让它
 * 看起来还能被预约 —— 这是保守失败（fail-safe）原则。
 */
@Component
public class AppointmentPOAssembler {

    public Appointment toDomain(AppointmentPO po) {
        if (po == null) {
            return null;
        }
        AppointmentStatus status = AppointmentStatus.fromCode(po.getStatus());
        Money payAmount = po.getPayAmount() == null
                ? Money.zero()
                : new Money(po.getPayAmount());
        Appointment appointment = Appointment.restore(
                po.getId(),
                po.getAppointmentNo(),
                po.getStoreId(),
                po.getBarberId(),
                po.getMemberId(),
                po.getServiceId(),
                po.getAppointmentDate(),
                po.getStartTime(),
                po.getEndTime(),
                status == null ? AppointmentStatus.CANCELED : status,
                payAmount,
                po.getCancelReason(),
                po.getVersion() == null ? 0 : po.getVersion(),
                po.getCreatedAt(),
                po.getUpdatedAt());
        appointment.setOrderSource(po.getOrderSource());
        appointment.setTicketId(po.getTicketId());
        appointment.setReviewToken(po.getReviewToken());
        appointment.setRemark(po.getRemark());
        appointment.setOriginalAmount(po.getOriginalAmount());
        appointment.setDiscountRate(po.getDiscountRate());
        appointment.setMembershipType(po.getMembershipType());
        appointment.setServiceName(po.getServiceName());
        appointment.setStoreName(po.getStoreName());
        appointment.setBarberName(po.getBarberName());
        return appointment;
    }

    /** 领域对象 → 新 PO（不含 id/version/审计字段） */
    public AppointmentPO toNewPO(Appointment appointment) {
        AppointmentPO po = new AppointmentPO();
        po.setAppointmentNo(appointment.getAppointmentNo());
        po.setStoreId(appointment.getStoreId());
        po.setBarberId(appointment.getBarberId());
        po.setMemberId(appointment.getMemberId());
        po.setServiceId(appointment.getServiceId());
        po.setAppointmentDate(appointment.getAppointmentDate());
        po.setStartTime(appointment.getStartTime());
        po.setEndTime(appointment.getEndTime());
        po.setStatus(appointment.getStatus().getCode());
        po.setPayAmount(toBigDecimal(appointment.getPayAmount()));
        po.setCancelReason(appointment.getCancelReason());
        po.setOrderSource(appointment.getOrderSource());
        po.setTicketId(appointment.getTicketId());
        po.setReviewToken(appointment.getReviewToken());
        po.setRemark(appointment.getRemark());
        po.setOriginalAmount(appointment.getOriginalAmount());
        po.setDiscountRate(appointment.getDiscountRate());
        po.setMembershipType(appointment.getMembershipType());
        po.setServiceName(appointment.getServiceName());
        po.setStoreName(appointment.getStoreName());
        po.setBarberName(appointment.getBarberName());
        return po;
    }

    /** 同步可变字段到已有 PO（不碰 id/version/审计字段） */
    public void applyToExistingPO(Appointment appointment, AppointmentPO po) {
        po.setStatus(appointment.getStatus().getCode());
        po.setCancelReason(appointment.getCancelReason());
        po.setPayAmount(toBigDecimal(appointment.getPayAmount()));
        po.setBarberId(appointment.getBarberId());
        po.setBarberName(appointment.getBarberName());
        po.setAppointmentDate(appointment.getAppointmentDate());
        po.setStartTime(appointment.getStartTime());
        po.setEndTime(appointment.getEndTime());
    }

    private static BigDecimal toBigDecimal(Money money) {
        return money == null ? BigDecimal.ZERO : money.amount();
    }
}
