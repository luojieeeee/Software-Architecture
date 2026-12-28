package com.jianai.barber.infrastructure.persistence;

import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberQuery;
import com.jianai.barber.domain.BarberRepository;
import com.jianai.barber.domain.BarberSlice;
import com.jianai.barber.domain.BarberStatus;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 技师仓储实现（基础设施层）。
 */
@Repository
@RequiredArgsConstructor
public class BarberRepositoryImpl implements BarberRepository {

    private final BarberMapper mapper;

    private final BarberPOAssembler assembler;

    @Override
    public Optional<Barber> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<Barber> findByIdForUpdate(Long id) {
        return Optional.ofNullable(assembler.toDomain(mapper.selectByIdForUpdate(id)));
    }

    @Override
    public List<Barber> findByStoreId(Long storeId, int limit) {
        if (storeId == null) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        LambdaQueryWrapper<BarberPO> wrapper = new LambdaQueryWrapper<BarberPO>()
                .eq(BarberPO::getStoreId, storeId)
                .orderByAsc(BarberPO::getId)
                .last("LIMIT " + safeLimit);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public List<Barber> findBookableByStore(Long storeId, int limit) {
        if (storeId == null) {
            return findBookableAll(limit);
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        // 只取「在岗」—— 休息与离职技师不出现在顾客端可约列表（C2 状态过滤）
        LambdaQueryWrapper<BarberPO> wrapper = new LambdaQueryWrapper<BarberPO>()
                .eq(BarberPO::getStoreId, storeId)
                .eq(BarberPO::getStatus, BarberStatus.ON_DUTY.getCode())
                .orderByDesc(BarberPO::getRating)
                .last("LIMIT " + safeLimit);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public List<Barber> findBookableAll(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        // 跨门店：仅取在岗可预约技师，按门店、评分排序
        LambdaQueryWrapper<BarberPO> wrapper = new LambdaQueryWrapper<BarberPO>()
                .eq(BarberPO::getStatus, BarberStatus.ON_DUTY.getCode())
                .orderByAsc(BarberPO::getStoreId)
                .orderByDesc(BarberPO::getRating)
                .last("LIMIT " + safeLimit);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public BarberSlice findByPage(int current, int size, BarberQuery query) {
        int safeCurrent = Math.max(1, current);
        int safeSize = Math.max(1, Math.min(size, 100));
        BarberQuery cond = query == null ? BarberQuery.empty() : query;

        LambdaQueryWrapper<BarberPO> wrapper = new LambdaQueryWrapper<>();
        if (cond.storeId() != null) {
            wrapper.eq(BarberPO::getStoreId, cond.storeId());
        }
        if (cond.keyword() != null && !cond.keyword().isBlank()) {
            String kw = cond.keyword().trim();
            wrapper.and(w -> w.like(BarberPO::getName, kw).or().like(BarberPO::getPhone, kw));
        }
        if (cond.status() != null) {
            wrapper.eq(BarberPO::getStatus, cond.status());
        }
        if (cond.level() != null) {
            wrapper.eq(BarberPO::getLevel, cond.level());
        }
        wrapper.orderByDesc(BarberPO::getId);

        Page<BarberPO> page = mapper.selectPage(new Page<>(safeCurrent, safeSize), wrapper);
        List<Barber> content = page.getRecords().stream()
                .map(assembler::toDomain)
                .toList();
        return new BarberSlice(page.getTotal(), content);
    }

    @Override
    public Barber save(Barber barber) {
        if (barber.getId() == null) {
            BarberPO po = assembler.toNewPO(barber);
            mapper.insert(po);
            barber.assignId(po.getId());
            return barber;
        }
        BarberPO existing = mapper.selectById(barber.getId());
        if (existing == null) {
            throw new IllegalStateException("并发删除：技师 ID " + barber.getId() + " 已不存在");
        }
        assembler.applyToExistingPO(barber, existing);
        int affected = mapper.updateById(existing);
        if (affected == 0) {
            throw new IllegalStateException("并发修改：技师 ID " + barber.getId() + " 已被他人修改");
        }
        return barber;
    }

    @Override
    public void deleteById(Long id) {
        if (id != null) {
            mapper.deleteById(id);
        }
    }

    @Override
    public boolean existsByPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return false;
        }
        LambdaQueryWrapper<BarberPO> wrapper = new LambdaQueryWrapper<BarberPO>()
                .eq(BarberPO::getPhone, phone.trim());
        return mapper.selectCount(wrapper) > 0;
    }
}
