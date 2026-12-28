package com.jianai.appointment.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 预约仓储接口（依赖倒置，接口在 domain 层）。
 */
public interface AppointmentRepository {

    List<AppointmentSummary> findSummaries(List<Long> ids);

    /** 按 ID 查询 */
    Optional<Appointment> findById(Long id);

    boolean hasClosure(Long storeId, Long barberId, LocalDateTime start, LocalDateTime end);

    void lockMember(Long memberId);
    List<Appointment> findOccupyingByMember(Long memberId);
    Optional<Appointment> findByTicketId(Long ticketId);
    Optional<Appointment> findByReviewToken(String token);
    boolean hasActiveCheckin(String appointmentNo);

    Optional<Appointment> findByIdForUpdate(Long id);

    /** 按预约单号查询（对外查询入口，顾客报单号用） */
    Optional<Appointment> findByAppointmentNo(String appointmentNo);

    /** 查询某会员的预约列表（按开始时间倒序） */
    List<Appointment> findByMemberId(Long memberId, int limit);

    /**
     * 查询某技师在某日期下**仍占用时段**的预约。
     *
     * <p>「占用」= 非终态（未取消、未完成、未爽约）。用于创建预约前的
     * 内存冲突预检，以及可约时段计算时剔除已被占的时段。
     */
    List<Appointment> findOccupyingByBarberAndDate(Long barberId, LocalDate date);

    List<Appointment> findOccupyingInRange(Long barberId, LocalDate from, LocalDate through);

    /** 分页查询 */
    AppointmentSlice findByPage(int current, int size, AppointmentQuery query);

    /**
     * 保存（新增或更新）。
     *
     * <p><b>实现必须处理唯一索引冲突：</b>{@code uk_active_slot}
     * （V10 起为生成列索引，仅活跃预约参与）冲突说明并发下时段被抢，
     * 实现应将其转换为
     * {@code BizException(ErrorCode.APPOINTMENT_SLOT_TAKEN)} ——
     * 基础设施异常不应裸露给上层（见 GlobalExceptionHandler 注释）。
     */
    Appointment save(Appointment appointment);

    /**
     * J1 定时任务：扫描指定状态且创建时间早于阈值的预约（未支付超时取消）。
     */
    List<Appointment> findByStatusAndCreatedBefore(AppointmentStatus status, LocalDateTime threshold);

    /**
     * J2 定时任务：扫描 CONFIRMED 且服务开始时间早于阈值的预约（超时未到店 → 爽约）。
     */
    List<Appointment> findConfirmedBeforeServiceStart(LocalDateTime threshold);
}
