package com.jianai.common.result;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 分页返回体。
 *
 * <p>刻意<b>不</b>引入 MyBatis-Plus 的 {@code IPage} —— common 模块必须保持
 * 与 ORM 无关的纯净性（05-开发架构视图.md §5.7：common 不得依赖具体持久化技术）。
 * 由各模块的 Controller 自行把 IPage 拆成 4 个参数传入：
 * <pre>
 *   IPage&lt;XxxResponse&gt; page = service.page(req);
 *   return Result.ok(PageResult.of(page.getTotal(), page.getCurrent(),
 *                                 page.getSize(), page.getRecords()));
 * </pre>
 *
 * <p>字段刻意与 MyBatis-Plus 的 IPage 命名保持一致，降低前后端认知成本。
 *
 * @param <T> 列表元素类型
 */
public final class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    private final long total;

    /** 当前页码，从 1 开始 */
    private final long current;

    /** 每页条数 */
    private final long size;

    /** 当前页数据 */
    private final List<T> records;

    private PageResult(long total, long current, long size, List<T> records) {
        this.total = total;
        this.current = current;
        this.size = size;
        this.records = records == null ? Collections.emptyList() : records;
    }

    /** 手动构造（推荐） */
    public static <T> PageResult<T> of(long total, long current, long size, List<T> records) {
        return new PageResult<>(total, current, size, records);
    }

    /** 空分页 */
    public static <T> PageResult<T> empty(long current, long size) {
        return new PageResult<>(0L, current, size, Collections.emptyList());
    }

    /**
     * 实体 → DTO 转换。
     *
     * <p>Controller 层不应直接返回领域实体（会暴露内部结构、
     * 且实体变化会破坏接口契约），统一经此方法转换。
     */
    public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
        List<R> mapped = this.records.stream()
                .map(mapper)
                .collect(Collectors.toList());
        return new PageResult<>(this.total, this.current, this.size, mapped);
    }

    /** 总页数 */
    public long getPages() {
        return size == 0 ? 0 : (total + size - 1) / size;
    }

    /** 是否有上一页 */
    public boolean hasPrevious() {
        return current > 1;
    }

    /** 是否有下一页 */
    public boolean hasNext() {
        return current < getPages();
    }

    public long getTotal() {
        return total;
    }

    public long getCurrent() {
        return current;
    }

    public long getSize() {
        return size;
    }

    public List<T> getRecords() {
        return records;
    }

    @Override
    public String toString() {
        return "PageResult{total=" + total + ", current=" + current
                + ", size=" + size + ", records=" + records.size() + "}";
    }
}
