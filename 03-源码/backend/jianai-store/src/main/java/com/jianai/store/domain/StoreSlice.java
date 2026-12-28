package com.jianai.store.domain;

import java.util.Collections;
import java.util.List;

/**
 * 门店分页查询结果。
 *
 * <p><b>为什么不用 MyBatis-Plus 的 IPage：</b>那会让 application/controller
 * 层直接依赖 ORM 类型，持久化技术一旦更换（如换 JOOQ），调用点全部要改。
 * 用 domain 层自己的记录类型，调用链与 ORM 彻底解耦。
 *
 * @param total   符合条件的总记录数
 * @param content 当前页数据
 */
public record StoreSlice(long total, List<Store> content) {

    /** 紧凑构造器：防御 null，并返回不可变列表 */
    public StoreSlice {
        content = content == null ? Collections.emptyList() : List.copyOf(content);
    }

    /** 空结果 */
    public static StoreSlice empty() {
        return new StoreSlice(0L, Collections.emptyList());
    }
}
