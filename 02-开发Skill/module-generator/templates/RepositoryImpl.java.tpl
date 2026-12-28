package com.jianai.__MODULE__.infrastructure.persistence;

import com.jianai.__MODULE__.domain.__ENTITY__;
import com.jianai.__MODULE__.domain.__ENTITY__Repository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * __ENTITY__ 仓储实现（基础设施层）。
 *
 * <p>约束：
 * <ul>
 *   <li>只依赖 domain，禁止反向依赖 application；</li>
 *   <li>只做持久化适配，禁止承载业务规则；</li>
 *   <li>持久化框架（MyBatis-Plus 等）只在本层出现。</li>
 * </ul>
 */
@Repository
@RequiredArgsConstructor
public class __ENTITY__RepositoryImpl implements __ENTITY__Repository {

    private final __ENTITY__Mapper __ENTITY_LOWER__Mapper;

    @Override
    public Optional<__ENTITY__> findById(Long id) {
        // TODO: 委托 Mapper 查询并做 PO <-> 领域实体 转换
        return __ENTITY_LOWER__Mapper.selectById(id);
    }

    @Override
    public List<__ENTITY__> page(int page, int size) {
        // TODO: 分页查询，size 上限保护
        throw new UnsupportedOperationException("TODO: 实现分页查询");
    }

    @Override
    public __ENTITY__ save(__ENTITY__ entity) {
        // TODO: 新增/更新分支
        return __ENTITY_LOWER__Mapper.save(entity);
    }
}
