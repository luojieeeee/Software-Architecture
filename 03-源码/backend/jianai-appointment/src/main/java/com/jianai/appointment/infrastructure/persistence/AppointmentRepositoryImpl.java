package com.jianai.appointment.infrastructure.persistence;

import com.jianai.appointment.domain.Appointment;
import com.jianai.appointment.domain.AppointmentQuery;
import com.jianai.appointment.domain.AppointmentRepository;
import com.jianai.appointment.domain.AppointmentSlice;
import com.jianai.appointment.domain.AppointmentStatus;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 预约仓储实现（基础设施层）。
 *
 * <p><b>本类是三层防超卖的最后一道（也是最可靠的一道）：</b>
 * <ol>
 *   <li>Redis 锁 —— 挡住绝大多数并发，但可能失效（如 Redis 重启）</li>
 *   <li>内存冲突预检 —— 挡同库重复，但多实例部署下各自为政</li>
 *   <li><b>数据库唯一索引 uk_active_slot</b>（生成列 active_slot_key，
 *       仅活跃预约非空，V10 起替代原 uk_barber_date_slot）—— 唯一在所有
 *       情况下都有效的机制。前两层失效时由它兜底</li>
 * </ol>
 *
 * <p>因此 {@link #save} 必须把 {@link DuplicateKeyException} 转换为
 * {@link ErrorCode#APPOINTMENT_SLOT_TAKEN}，让上层拿到业务语义而非 SQL 异常。
 * 这正是「为什么三层都要有」的实证：失效模式不重叠。
 */
@Slf4j
@Repository
public class AppointmentRepositoryImpl implements AppointmentRepository {

    private final AppointmentMapper mapper;

    private final AppointmentPOAssembler assembler;

    public AppointmentRepositoryImpl(AppointmentMapper mapper,
                                     AppointmentPOAssembler assembler) {
        this.mapper = mapper;
        this.assembler = assembler;
    }

    @Override
    public List<com.jianai.appointment.domain.AppointmentSummary> findSummaries(List<Long> ids) {
        return ids.isEmpty() ? List.of() : mapper.findSummaries(ids);
    }

    @Override
    public boolean hasClosure(Long storeId, Long barberId, LocalDateTime start, LocalDateTime end) {
        return mapper.hasClosure(storeId, barberId, start, end);
    }

    @Override
    public void lockMember(Long memberId) {
        if (mapper.lockMember(memberId) == null) throw new BizException(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Override
    public List<Appointment> findOccupyingByMember(Long memberId) {
        return mapper.selectList(new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getMemberId, memberId).in(AppointmentPO::getStatus, 0, 1, 2))
                .stream().map(assembler::toDomain).toList();
    }

    @Override
    public Optional<Appointment> findByTicketId(Long ticketId) {
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getTicketId, ticketId))));
    }

    @Override
    public Optional<Appointment> findByReviewToken(String token) {
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getReviewToken, token))));
    }

    @Override
    public boolean hasActiveCheckin(String number) { return mapper.hasActiveCheckin(number); }

    @Override
    public Optional<Appointment> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<Appointment> findByIdForUpdate(Long id) {
        return Optional.ofNullable(assembler.toDomain(mapper.selectByIdForUpdate(id)));
    }

    @Override
    public Optional<Appointment> findByAppointmentNo(String appointmentNo) {
        if (appointmentNo == null || appointmentNo.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<AppointmentPO> wrapper = new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getAppointmentNo, appointmentNo.trim());
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(wrapper)));
    }

    @Override
    public List<Appointment> findByMemberId(Long memberId, int limit) {
        if (memberId == null) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        LambdaQueryWrapper<AppointmentPO> wrapper = new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getMemberId, memberId)
                .orderByDesc(AppointmentPO::getAppointmentDate)
                .orderByDesc(AppointmentPO::getStartTime, AppointmentPO::getId)
                .last("LIMIT " + safeLimit);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public List<Appointment> findOccupyingByBarberAndDate(Long barberId, LocalDate date) {
        return findOccupyingInRange(barberId, date, date);
    }

    @Override
    public List<Appointment> findOccupyingInRange(Long barberId, LocalDate from, LocalDate through) {
        if (barberId == null || from == null || through == null) {
            return List.of();
        }
        // 只取非终态：已取消/已完成/已爽约的预约不占用时段
        // 终态集合：COMPLETED(3) / CANCELED(4) / NO_SHOW(5)
        LambdaQueryWrapper<AppointmentPO> wrapper = new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getBarberId, barberId)
                .between(AppointmentPO::getAppointmentDate, from, through)
                .in(AppointmentPO::getStatus,
                        AppointmentStatus.PENDING.getCode(),
                        AppointmentStatus.CONFIRMED.getCode(),
                        AppointmentStatus.IN_SERVICE.getCode());
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public AppointmentSlice findByPage(int current, int size, AppointmentQuery query) {
        int safeCurrent = Math.max(1, current);
        int safeSize = Math.max(1, Math.min(size, 100));
        AppointmentQuery cond = query == null ? AppointmentQuery.empty() : query;

        LambdaQueryWrapper<AppointmentPO> wrapper = new LambdaQueryWrapper<>();
        if (cond.storeId() != null) {
            wrapper.eq(AppointmentPO::getStoreId, cond.storeId());
        }
        if (cond.barberId() != null) {
            wrapper.eq(AppointmentPO::getBarberId, cond.barberId());
        }
        if (cond.memberId() != null) {
            wrapper.eq(AppointmentPO::getMemberId, cond.memberId());
        }
        if (cond.dateFrom() != null) {
            wrapper.ge(AppointmentPO::getAppointmentDate, cond.dateFrom());
        }
        if (cond.dateTo() != null) {
            wrapper.le(AppointmentPO::getAppointmentDate, cond.dateTo());
        }
        if (cond.status() != null) {
            wrapper.eq(AppointmentPO::getStatus, cond.status());
        }
        if (cond.history() != null) {
            List<Integer> terminal = List.of(AppointmentStatus.COMPLETED.getCode(),
                    AppointmentStatus.CANCELED.getCode(), AppointmentStatus.NO_SHOW.getCode());
            if (cond.history()) {
                wrapper.in(AppointmentPO::getStatus, terminal);
            } else {
                wrapper.notIn(AppointmentPO::getStatus, terminal);
            }
        }
        if (cond.keyword() != null && !cond.keyword().isBlank()) {
            wrapper.like(AppointmentPO::getAppointmentNo, cond.keyword().trim());
        }
        wrapper.orderByDesc(AppointmentPO::getAppointmentDate)
                .orderByDesc(AppointmentPO::getStartTime, AppointmentPO::getId);

        Page<AppointmentPO> page = mapper.selectPage(new Page<>(safeCurrent, safeSize), wrapper);
        List<Appointment> content = page.getRecords().stream()
                .map(assembler::toDomain)
                .toList();
        return new AppointmentSlice(page.getTotal(), content);
    }

    @Override
    public List<Appointment> findByStatusAndCreatedBefore(AppointmentStatus status, LocalDateTime threshold) {
        if (status == null || threshold == null) {
            return List.of();
        }
        LambdaQueryWrapper<AppointmentPO> wrapper = new LambdaQueryWrapper<AppointmentPO>()
                .eq(AppointmentPO::getStatus, status.getCode())
                .lt(AppointmentPO::getCreatedAt, threshold);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public List<Appointment> findConfirmedBeforeServiceStart(LocalDateTime threshold) {
        if (threshold == null) {
            return List.of();
        }
        // 合并 (appointment_date, start_time) 为时间戳后与阈值比较，预编译参数防注入
        LambdaQueryWrapper<AppointmentPO> wrapper = new LambdaQueryWrapper<AppointmentPO>()
                .in(AppointmentPO::getStatus, AppointmentStatus.PENDING.getCode(), AppointmentStatus.CONFIRMED.getCode())
                .eq(AppointmentPO::getOrderSource, 0)
                .and(q -> q.apply("TIMESTAMP(appointment_date, start_time) <= {0}", java.sql.Timestamp.valueOf(threshold))
                        .or().apply("TIMESTAMP(appointment_date, start_time) + INTERVAL MOD(TIME_TO_SEC(TIMEDIFF(end_time,start_time))+86400,86400) SECOND <= {0}",
                                java.sql.Timestamp.valueOf(threshold.plusMinutes(30))));
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public Appointment save(Appointment appointment) {
        if (appointment.getId() == null) {
            return insert(appointment);
        }
        return update(appointment);
    }

    // ==================== 私有 ====================

    /**
     * 新增。
     *
     * <p>捕获 DuplicateKeyException 并转换为业务异常 ——
     * 这是「唯一索引兜底」发挥作用的瞬间，也是一条值得监控的信号：
     * 若该异常频繁出现，说明 Redis 锁或内存预检有漏洞。
     */
    private Appointment insert(Appointment appointment) {
        AppointmentPO po = assembler.toNewPO(appointment);
        try {
            mapper.insert(po);
        } catch (DuplicateKeyException e) {
            log.warn("预约时段唯一索引冲突 barberId={} date={} start={} —— 已由数据库兜底拦截",
                    appointment.getBarberId(), appointment.getAppointmentDate(),
                    appointment.getStartTime());
            throw new BizException(ErrorCode.APPOINTMENT_SLOT_TAKEN, e);
        }
        appointment.assignId(po.getId());
        return appointment;
    }

    /** 更新（走乐观锁） */
    private Appointment update(Appointment appointment) {
        AppointmentPO existing = mapper.selectById(appointment.getId());
        if (existing == null) {
            throw new BizException(ErrorCode.APPOINTMENT_NOT_FOUND);
        }
        assembler.applyToExistingPO(appointment, existing);
        int affected;
        try {
            affected = mapper.updateById(existing);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.APPOINTMENT_SLOT_TAKEN, e);
        }
        if (affected == 0) {
            // version 不匹配：他人在本事务执行期间修改了同一预约
            throw new BizException(ErrorCode.CONFLICT, "预约已被他人修改，请刷新后重试");
        }
        return assembler.toDomain(existing);
    }
}
