package com.jianai.appointment.job;

import com.jianai.appointment.application.AppointmentApplicationService;
import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.queue.domain.QueueTicket;
import com.jianai.queue.domain.QueueTicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 预约域定时任务（06-运行架构视图 §6.7）。
 *
 * <p><b>J1 未支付超时取消（每 1 分钟）：</b>扫描 {@code PENDING} 且创建时间早于
 * {@code now-15min} 的预约 → {@code CANCELED}，释放时段（终态不再占用）。
 *
 * <p><b>J2 爽约判定（每分钟）：</b>扫描 {@code PENDING/CONFIRMED} 且服务开始时间早于
 * {@code now-30min}（超时未到店）→ {@code NO_SHOW}。
 *
 * <p><b>正确性保证：</b>状态迁移一律走领域方法（{@code cancel/markNoShow}），
 * 由乐观锁（{@code @Version}）防并发覆盖；单条失败不影响同批其他记录。
 *
 * <p><b>异常必须吞掉：</b>定时任务在线程池内串行执行，抛异常会跳过后续任务。
 * 故每个任务整体 try-catch，单条处理再单独 try-catch（见 J4 注释同样约定）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentJob {

    private final AppointmentRepository appointmentRepository;
    private final AppointmentApplicationService appointments;
    private final QueueTicketRepository queueTickets;

    @Scheduled(fixedDelay = 5_000)
    public void finishServices() {
        LocalDateTime now = LocalDateTime.now();
        for (QueueTicket ticket : queueTickets.findDueServices(now)) {
            try {
                appointments.finishDueService(ticket.getId(), ticket.getBarberId(), now);
            } catch (RuntimeException e) {
                log.warn("结束到期服务失败 ticketId={}", ticket.getId(), e);
            }
        }
    }

    /** J1：未支付超时取消 —— 每分钟扫描一次 */
    @Scheduled(fixedDelay = 60_000)
    public void cancelUnpaid() {
        try {
            LocalDateTime threshold = LocalDateTime.now().minusMinutes(15);
            List<Appointment> pending = appointmentRepository
                    .findByStatusAndCreatedBefore(AppointmentStatus.PENDING, threshold);
            for (Appointment appt : pending) {
                try {
                    appointments.cancelExpiredUnpaid(appt.getId(), threshold);
                } catch (Exception e) {
                    log.warn("J1 取消预约失败 id={} reason={}", appt.getId(), e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("J1 未支付超时取消任务异常（已吞掉，不影响其他任务）", e);
        }
    }

    /** J2：爽约判定 —— 每分钟扫描一次 */
    @Scheduled(fixedDelay = 60_000)
    public void markNoShow() {
        try {
            LocalDateTime threshold = LocalDateTime.now().minusMinutes(30);
            List<Appointment> confirmed = appointmentRepository
                    .findConfirmedBeforeServiceStart(threshold);
            for (Appointment appt : confirmed) {
                try {
                    appointments.markExpiredNoShow(appt.getId(), threshold);
                } catch (Exception e) {
                    log.warn("J2 标记爽约失败 id={} reason={}", appt.getId(), e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("J2 爽约判定任务异常（已吞掉，不影响其他任务）", e);
        }
    }
}
