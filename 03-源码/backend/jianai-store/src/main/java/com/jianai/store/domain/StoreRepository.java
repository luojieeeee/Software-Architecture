package com.jianai.store.domain;

import java.util.List;
import java.util.Optional;

/**
 * 门店仓储接口。
 *
 * <p><b>依赖倒置（ADR-003）：</b>接口定义在 <b>domain</b> 层，
 * 实现放在 <b>infrastructure</b> 层。domain 只依赖本抽象，
 * 绝不依赖 MyBatis / Spring Data 等具体持久化技术。
 * 换掉 ORM 时，本接口一行都不用改。
 *
 * <p><b>返回类型约定：</b>单值用 {@link Optional} 而非返回 null，
 * 强制调用方处理「不存在」的情况，避免 NPE。
 * 集合查询一律带 limit 或分页，**禁止无界限全表扫描**（§5.7）。
 */
public interface StoreRepository {

    /** 按 ID 查询 */
    Optional<Store> findById(Long id);

    /** 按门店编码查询（编码全局唯一） */
    Optional<Store> findByCode(String code);

    /**
     * 查询所有营业中门店。
     *
     * @param limit 最大返回条数，防止误用成全表扫描
     */
    List<Store> findAllOpen(int limit);

    /**
     * 分页查询（按 ID 倒序，即后创建的在前）。
     *
     * <p>刻意返回 {@link StoreSlice} 而非 MyBatis-Plus 的 IPage ——
     * 让 application / controller 层与 ORM 解耦。
     *
     * @param current 页码，从 1 开始
     * @param size    每页条数，实现层会夹紧到 1~100
     * @param query   过滤条件，传 {@link StoreQuery#empty()} 表示无条件
     */
    StoreSlice findByPage(int current, int size, StoreQuery query);

    /**
     * 保存（新增或更新）。
     *
     * <p>实现需保证：insert 后回填自增 ID；update 走乐观锁。
     *
     * @return 持久化后的门店（含 ID）
     */
    Store save(Store store);

    /** 逻辑删除 */
    void deleteById(Long id);

    /** 编码是否已存在（创建前的唯一性预检） */
    boolean existsByCode(String code);
}
