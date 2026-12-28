package com.jianai.service.infrastructure.persistence;

import com.jianai.service.domain.ServiceItem;
import com.jianai.service.domain.ServiceItemRepository;
import com.jianai.service.domain.ServiceStatus;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 服务项目仓储实现（基础设施层）。
 */
@Repository
@RequiredArgsConstructor
public class ServiceItemRepositoryImpl implements ServiceItemRepository {

    private final ServiceItemMapper mapper;

    private final ServiceItemPOAssembler assembler;

    @Override
    public Optional<ServiceItem> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<ServiceItem> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<ServiceItemPO> wrapper = new LambdaQueryWrapper<ServiceItemPO>()
                .eq(ServiceItemPO::getCode, code.trim());
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(wrapper)));
    }

    @Override
    public List<ServiceItem> findAllOnSale(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        LambdaQueryWrapper<ServiceItemPO> wrapper = new LambdaQueryWrapper<ServiceItemPO>()
                .eq(ServiceItemPO::getStatus, ServiceStatus.ON_SALE.getCode())
                .orderByAsc(ServiceItemPO::getId)
                .last("LIMIT " + safeLimit);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public ServiceItem save(ServiceItem item) {
        if (item.getId() == null) {
            ServiceItemPO po = assembler.toNewPO(item);
            mapper.insert(po);
            item.assignId(po.getId());
            return item;
        }
        ServiceItemPO existing = mapper.selectById(item.getId());
        if (existing == null) {
            throw new IllegalStateException("并发删除：服务项目 ID " + item.getId() + " 已不存在");
        }
        assembler.applyToExistingPO(item, existing);
        int affected = mapper.updateById(existing);
        if (affected == 0) {
            throw new IllegalStateException("并发修改：服务项目 ID " + item.getId() + " 已被他人修改");
        }
        return item;
    }

    @Override
    public boolean existsByCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        LambdaQueryWrapper<ServiceItemPO> wrapper = new LambdaQueryWrapper<ServiceItemPO>()
                .eq(ServiceItemPO::getCode, code.trim());
        return mapper.selectCount(wrapper) > 0;
    }
}
