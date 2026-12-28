package com.jianai.service.domain;

import java.util.List;
import java.util.Optional;

/**
 * 服务项目仓储接口（依赖倒置，接口在 domain 层）。
 */
public interface ServiceItemRepository {

    /** 按 ID 查询 */
    Optional<ServiceItem> findById(Long id);

    /** 按编码查询 */
    Optional<ServiceItem> findByCode(String code);

    /** 查询所有上架中的服务项目（顾客端选择服务） */
    List<ServiceItem> findAllOnSale(int limit);

    /** 保存 */
    ServiceItem save(ServiceItem item);

    /** 编码是否已存在 */
    boolean existsByCode(String code);
}
