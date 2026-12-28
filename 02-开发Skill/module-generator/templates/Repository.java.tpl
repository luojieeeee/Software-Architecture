package com.jianai.__MODULE__.domain;

import java.util.List;
import java.util.Optional;

/**
 * __ENTITY__ 仓储接口。
 *
 * <p>依赖倒置：接口定义在 <b>domain</b> 层，实现放在 <b>infrastructure</b> 层。
 * domain 只依赖本抽象，绝不依赖具体持久化技术。
 * 所有查询必须分页，禁止提供无界限的全表查询方法。
 */
public interface __ENTITY__Repository {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体（可能为空）
     */
    Optional<__ENTITY__> findById(Long id);

    /**
     * 分页查询。
     *
     * @param page 页码（从 1 开始）
     * @param size 每页条数（服务端需限定上限，如 ≤100）
     * @return 当前页实体列表
     */
    List<__ENTITY__> page(int page, int size);

    /**
     * 保存（新增或更新，靠 id 判断）。
     *
     * @param entity 实体
     * @return 保存后的实体
     */
    __ENTITY__ save(__ENTITY__ entity);

    // TODO: 如需按业务条件查询，新增带具体条件参数的方法，避免返回全量
    // Optional<__ENTITY__> findByBizKey(String bizKey);
}
