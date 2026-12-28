package com.jianai.barber.domain;

import java.util.Collections;
import java.util.List;

/**
 * 技师分页查询结果（与 {@link com.jianai.store.domain.StoreSlice} 同构）。
 *
 * <p>刻意不复用 StoreSlice —— 那是 store 模块的类型，barber 依赖它会造成
 * 模块间不必要的耦合。两个 record 结构相同但归属清晰。
 *
 * @param total   总记录数
 * @param content 当前页数据
 */
public record BarberSlice(long total, List<Barber> content) {

    public BarberSlice {
        content = content == null ? Collections.emptyList() : List.copyOf(content);
    }

    public static BarberSlice empty() {
        return new BarberSlice(0L, Collections.emptyList());
    }
}
