package com.jianai.appointment.dto;

import com.jianai.common.query.PageQuery;

import java.time.LocalDate;

/**
 * 预约分页查询条件（管理端）。
 */
public class AppointmentPageQuery extends PageQuery {

    private Long storeId;

    private Long barberId;

    private Long memberId;

    /** 预约日期起（含） */
    private LocalDate dateFrom;

    /** 预约日期止（含） */
    private LocalDate dateTo;

    /** 状态过滤：0 待确认 / 1 已确认 / 2 服务中 / 3 已完成 / 4 已取消 / 5 已爽约 */
    private Integer status;

    /** 预约单号模糊搜索 */
    private String keyword;

    private Boolean history;

    public Boolean getHistory() {
        return history;
    }

    public void setHistory(Boolean history) {
        this.history = history;
    }

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public Long getBarberId() {
        return barberId;
    }

    public void setBarberId(Long barberId) {
        this.barberId = barberId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public LocalDate getDateFrom() {
        return dateFrom;
    }

    public void setDateFrom(LocalDate dateFrom) {
        this.dateFrom = dateFrom;
    }

    public LocalDate getDateTo() {
        return dateTo;
    }

    public void setDateTo(LocalDate dateTo) {
        this.dateTo = dateTo;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
