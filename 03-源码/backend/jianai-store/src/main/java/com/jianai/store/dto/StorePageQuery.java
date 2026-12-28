package com.jianai.store.dto;

import com.jianai.common.query.PageQuery;

/**
 * 门店分页查询条件。
 *
 * <p>继承 {@link PageQuery} 获得 current/size/sortBy 三个标准参数，
 * 只追加本模块特有的 keyword。这样所有模块的分页接口参数命名一致，
 * 前端可以写统一的分页组件。
 */
public class StorePageQuery extends PageQuery {

    /** 按门店名称或编码模糊搜索（可选） */
    private String keyword;

    /** 按状态过滤：0 已停业 / 1 营业中（可选，不传则查全部） */
    private Integer status;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
