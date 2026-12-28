package com.jianai.member.dto;

import com.jianai.common.query.PageQuery;

/**
 * 会员分页查询（管理端会员列表）。
 *
 * <p>keyword 匹配会员编号 / 脱敏手机号（手机号不明文存储，
 * 检索走 phone_hash，此处 keyword 仅对已脱敏展示值做模糊匹配）。
 */
public class MemberPageQuery extends PageQuery {

    private String keyword;

    /** 等级筛选：0 普通 / 1 银卡 / 2 金卡 / 3 钻石；空 = 不限 */
    private Integer level;

    /** 状态筛选：1 正常 / 0 冻结；空 = 不限 */
    private Integer status;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
