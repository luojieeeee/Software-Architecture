package com.jianai.store.infrastructure.persistence;

import com.jianai.store.domain.Store;
import com.jianai.store.domain.StoreQuery;
import com.jianai.store.domain.StoreRepository;
import com.jianai.store.domain.StoreSlice;
import com.jianai.store.domain.StoreStatus;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 门店仓储实现（基础设施层）。
 *
 * <p><b>这是依赖倒置的落地处：</b>domain 定义了
 * {@link StoreRepository} 接口，本类实现它并注入 MyBatis-Plus。
 * domain 层从头到尾不知道 MyBatis 的存在。
 *
 * <p><b>乐观锁说明：</b>更新走「先查后改」，PO 上带 {@code version}，
 * MyBatis-Plus 的 {@code @Version} 会自动在 UPDATE 后自动 +1 并校验。
 * 若 version 不匹配（他人已改），updateById 影响行数为 0，
 * 此时由 application 层转换为冲突异常。
 */
@Repository
@RequiredArgsConstructor
public class StoreRepositoryImpl implements StoreRepository {

    private final StoreMapper mapper;

    private final StorePOAssembler assembler;

    @Override
    public Optional<Store> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(assembler.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<Store> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<StorePO> wrapper = new LambdaQueryWrapper<StorePO>()
                .eq(StorePO::getCode, code.trim());
        return Optional.ofNullable(assembler.toDomain(mapper.selectOne(wrapper)));
    }

    @Override
    public List<Store> findAllOpen(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        LambdaQueryWrapper<StorePO> wrapper = new LambdaQueryWrapper<StorePO>()
                .eq(StorePO::getStatus, StoreStatus.OPEN.getCode())
                .orderByAsc(StorePO::getId)
                .last("LIMIT " + safeLimit);
        return mapper.selectList(wrapper).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public StoreSlice findByPage(int current, int size, StoreQuery query) {
        int safeCurrent = Math.max(1, current);
        int safeSize = Math.max(1, Math.min(size, 100));
        StoreQuery cond = query == null ? StoreQuery.empty() : query;

        LambdaQueryWrapper<StorePO> wrapper = new LambdaQueryWrapper<>();
        // keyword 非空时按名称或编码模糊匹配
        if (cond.keyword() != null && !cond.keyword().isBlank()) {
            String kw = cond.keyword().trim();
            wrapper.and(w -> w.like(StorePO::getName, kw).or().like(StorePO::getCode, kw));
        }
        // status 非空时按状态过滤
        if (cond.status() != null) {
            wrapper.eq(StorePO::getStatus, cond.status());
        }
        wrapper.orderByDesc(StorePO::getId);

        Page<StorePO> page = mapper.selectPage(new Page<>(safeCurrent, safeSize), wrapper);
        List<Store> content = page.getRecords().stream()
                .map(assembler::toDomain)
                .toList();
        return new StoreSlice(page.getTotal(), content);
    }

    @Override
    public Store save(Store store) {
        if (store.getId() == null) {
            StorePO po = assembler.toNewPO(store);
            mapper.insert(po);
            store.assignId(po.getId());
            return store;
        }
        // 更新：必须先查出 PO 以携带 version，否则乐观锁失效
        StorePO existing = mapper.selectById(store.getId());
        if (existing == null) {
            throw new IllegalStateException("并发删除：门店 ID " + store.getId() + " 已不存在");
        }
        assembler.applyToExistingPO(store, existing);
        int affected = mapper.updateById(existing);
        if (affected == 0) {
            throw new IllegalStateException("并发修改：门店 ID " + store.getId() + " 已被他人修改");
        }
        return store;
    }

    @Override
    public void deleteById(Long id) {
        if (id != null) {
            // @TableLogic 使此行实际执行为 UPDATE ... SET deleted = 1
            mapper.deleteById(id);
        }
    }

    @Override
    public boolean existsByCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        LambdaQueryWrapper<StorePO> wrapper = new LambdaQueryWrapper<StorePO>()
                .eq(StorePO::getCode, code.trim());
        return mapper.selectCount(wrapper) > 0;
    }
}
