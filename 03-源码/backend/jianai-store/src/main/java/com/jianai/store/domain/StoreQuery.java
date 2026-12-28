package com.jianai.store.domain;

/**
 * 门店查询条件。
 *
 * <p><b>为什么用 domain 的记录类型而不是把 keyword/status 直接当参数：</b>
 * 1. 参数超过 3 个就容易传错顺序，尤其在测试代码里
 * 2. 查询条件本身是「业务语义」（按名称搜、按状态筛），属于领域概念
 * 3. 将来加条件（如按城市）只需给 record 加一个字段，接口签名不变
 *
 * @param keyword 名称/编码模糊搜索词，null 或空表示不限制
 * @param status  状态过滤，null 表示不限制（见 {@link StoreStatus}）
 */
public record StoreQuery(String keyword, Integer status) {

    /** 无条件查询 */
    public static StoreQuery empty() {
        return new StoreQuery(null, null);
    }
}
