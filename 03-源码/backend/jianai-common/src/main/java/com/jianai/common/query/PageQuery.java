package com.jianai.common.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 分页查询参数基类。
 *
 * <p>各模块的分页 DTO 继承本类即可获得 current/size 两个标准参数，
 * 避免每个模块重复定义。
 *
 * <pre>
 *   // 模块内 DTO
 *   public class BarberPageQuery extends PageQuery {
 *       private String keyword;
 *   }
 *
 *   // Controller
 *   public Result&lt;PageResult&lt;BarberResponse&gt;&gt; page(@Valid BarberPageQuery query) { ... }
 * </pre>
 *
 * <p><b>为什么 size 上限设 100：</b>防止前端误传 size=100000
 * 把全表拉进内存。需要导出的场景应由 report 模块单独提供异步导出接口。
 */
public class PageQuery {

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码必须从 1 开始")
    private long current = 1;

    /** 每页条数 */
    @Min(value = 1, message = "每页至少 1 条")
    @Max(value = 100, message = "每页最多 100 条")
    private long size = 10;

    /** 排序字段（可选，由各模块白名单校验，防 SQL 注入） */
    private String sortBy;

    /** 是否升序，默认降序（最新优先） */
    private boolean asc = false;

    public long getCurrent() {
        return current;
    }

    public void setCurrent(long current) {
        this.current = current;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public String getSortBy() {
        return sortBy;
    }

    public void setSortBy(String sortBy) {
        this.sortBy = sortBy;
    }

    public boolean isAsc() {
        return asc;
    }

    public void setAsc(boolean asc) {
        this.asc = asc;
    }

    @Override
    public String toString() {
        return "PageQuery{current=" + current + ", size=" + size
                + ", sortBy='" + sortBy + "', asc=" + asc + '}';
    }
}
