package com.jianai.barber.dto;

import com.jianai.common.query.PageQuery;

/**
 * 技师分页查询条件。
 */
public class BarberPageQuery extends PageQuery {

    /** 门店 ID，不传则由服务层按当前登录人数据范围决定（C1 数据隔离） */
    private Long storeId;

    /** 姓名/手机号模糊搜索 */
    private String keyword;

    /** 在岗状态过滤：0 休息 / 1 在岗 / 2 离职 */
    private Integer status;

    /** 职级过滤：1 学徒 / 2 技师 / 3 资深 / 4 总监 */
    private Integer level;

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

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

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }
}
