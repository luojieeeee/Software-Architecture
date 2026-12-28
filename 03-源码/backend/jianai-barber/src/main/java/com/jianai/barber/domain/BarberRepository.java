package com.jianai.barber.domain;

import java.util.List;
import java.util.Optional;

/**
 * 技师仓储接口（依赖倒置，接口在 domain 层）。
 */
public interface BarberRepository {

    /** 按 ID 查询 */
    Optional<Barber> findById(Long id);

    /** 在当前事务内锁定技师，串行处理预约提交与排班修改。 */
    Optional<Barber> findByIdForUpdate(Long id);

    /** 查询某门店下的技师（不分状态，供管理端列表用） */
    List<Barber> findByStoreId(Long storeId, int limit);

    /**
     * 查询某门店下**可预约**的技师（在岗且未离职）。
     *
     * <p>这是顾客端选择技师的入口，C2 场景下状态过滤是硬要求。
     */
    List<Barber> findBookableByStore(Long storeId, int limit);

    /** 跨门店查询全部在岗可预约技师（门店筛选为「全部」时）。 */
    List<Barber> findBookableAll(int limit);

    /** 分页查询 */
    BarberSlice findByPage(int current, int size, BarberQuery query);

    /** 保存（新增或更新） */
    Barber save(Barber barber);

    /** 逻辑删除 */
    void deleteById(Long id);

    /** 手机号是否已被其他技师使用 */
    boolean existsByPhone(String phone);
}
