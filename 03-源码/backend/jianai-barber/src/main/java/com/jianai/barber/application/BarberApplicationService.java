package com.jianai.barber.application;

import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.PageResult;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberLevel;
import com.jianai.barber.domain.BarberQuery;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.barber.domain.BarberSlice;
import com.jianai.barber.domain.BarberServiceOccupancy;
import com.jianai.barber.domain.BarberStatus;
import com.jianai.barber.dto.BarberPageQuery;
import com.jianai.barber.dto.BarberResponse;
import com.jianai.barber.dto.CreateBarberRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 技师应用服务。
 *
 * <p>与 {@code StoreApplicationService} 结构对称，便于对照阅读。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BarberApplicationService {

    private final BarberRepository barberRepository;
    private final BarberServiceOccupancy occupancy;

    /** 创建技师 */
    @Transactional
    public BarberResponse create(CreateBarberRequest request) {
        resolveStoreScope(request.getStoreId());
        if (barberRepository.existsByPhone(request.getPhone())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该手机号已被其他技师使用");
        }
        Barber barber = Barber.create(
                request.getStoreId(),
                request.getName(),
                request.getPhone(),
                request.getLevel() == null ? BarberLevel.BARBER : request.getLevel());
        Barber saved = barberRepository.save(barber);
        log.info("创建技师成功 id={} name={}", saved.getId(), saved.getName());
        return BarberResponse.from(saved, false);
    }

    /** 查询技师详情 */
    @Transactional(readOnly = true)
    public BarberResponse getById(Long id) {
        return describe(List.of(findOrThrow(id))).get(0);
    }

    /**
     * 分页查询（管理端）。
     *
     * <p>与顾客端 {@link #listBookable} 的关键区别：<b>不做在岗状态过滤</b> ——
     * 休息(OFF_DUTY)与离职(RESIGNED)技师仍要出现在管理端，否则店长无法把
     * 下班的技师重新排班上岗（状态机 {@code OFF_DUTY ⇄ ON_DUTY} 双向可达，
     * 但列表里看不见就无从触发）。
     */
    @Transactional(readOnly = true)
    public PageResult<BarberResponse> page(BarberPageQuery query) {
        Long storeId = resolveStoreScope(query.getStoreId());
        BarberSlice slice = barberRepository.findByPage(
                (int) query.getCurrent(),
                (int) query.getSize(),
                new BarberQuery(storeId, query.getKeyword(),
                        query.getStatus(), query.getLevel()));
        List<BarberResponse> records = describe(slice.content());
        return PageResult.of(slice.total(), query.getCurrent(), query.getSize(), records);
    }

    /**
     * 查询某门店下可预约的技师（顾客端）。
     *
     * <p>按评分倒序，让口碑好的技师排前面。
     */
    @Transactional(readOnly = true)
    public List<BarberResponse> listBookable(Long storeId) {
        List<Barber> barbers = (storeId == null)
                ? barberRepository.findBookableAll(200)
                : barberRepository.findBookableByStore(storeId, 50);
        return describe(barbers);
    }

    @Transactional
    public void clockIn(Long id) {
        setWorkStatus(id, BarberStatus.ON_DUTY);
    }

    @Transactional
    public void clockOut(Long id) {
        setWorkStatus(id, BarberStatus.OFF_DUTY);
    }

    @Transactional
    public void resign(Long id) {
        setWorkStatus(id, BarberStatus.RESIGNED);
    }

    @Transactional
    public BarberResponse promote(Long id, BarberLevel newLevel) {
        Barber barber = findManagedForUpdate(id);
        if (newLevel == null || newLevel.getCode() <= barber.getLevel().getCode()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "晋升只能提升职级，当前 " + barber.getLevel().getLabel());
        }
        if (barber.getStatus() == BarberStatus.RESIGNED) {
            throw new BizException(ErrorCode.BAD_REQUEST, "已离职技师不能晋升");
        }
        barber.setLevel(newLevel);
        return describe(List.of(barberRepository.save(barber))).get(0);
    }

    private List<BarberResponse> describe(List<Barber> barbers) {
        var serving = occupancy.servingBarberIds(barbers.stream().map(Barber::getId).toList());
        return barbers.stream()
                .map(barber -> BarberResponse.from(barber, serving.contains(barber.getId())))
                .toList();
    }

    private void setWorkStatus(Long id, BarberStatus next) {
        Barber barber = findManagedForUpdate(id);
        if (barber.getStatus() == BarberStatus.RESIGNED && next != BarberStatus.RESIGNED) {
            throw new BizException(ErrorCode.BAD_REQUEST, "已离职技师不能变更在岗状态");
        }
        barber.setStatus(next);
        barberRepository.save(barber);
    }

    private Barber findManagedForUpdate(Long id) {
        Barber barber = barberRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
        resolveStoreScope(barber.getStoreId());
        return barber;
    }

    private Barber findOrThrow(Long id) {
        return barberRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.BARBER_NOT_FOUND));
    }

    /**
     * 管理端技师列表的数据级过滤（RBAC 第 ③ 层）。
     *
     * <p>管理员：全域可见（storeId 可空 = 全部门店）。
     * 店长：强制收敛到本店；显式传入其他门店视为越权，抛 {@code 5006}。
     * 其余角色：抛 {@code 403}（接口层 {@code barber:manage} 已拦，此处纵深防御）。
     */
    private Long resolveStoreScope(Long requestedStoreId) {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin()) {
            return requestedStoreId;
        }
        if (RoleCode.MANAGER.name().equals(current.role())) {
            if (current.storeId() == null) {
                throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED, "账号未绑定门店");
            }
            if (requestedStoreId != null && !requestedStoreId.equals(current.storeId())) {
                log.warn("技师列表越权拦截：userId={} 尝试查看门店 {}（所属门店 {}）",
                        current.userId(), requestedStoreId, current.storeId());
                throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
            }
            return current.storeId();
        }
        throw new BizException(ErrorCode.FORBIDDEN, "无权查看技师档案");
    }
}
