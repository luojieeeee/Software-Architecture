package com.jianai.report.dto;

import com.jianai.report.domain.ReportDaily;
import lombok.Data;

import java.io.Serializable;

/** 日报行返回体（营业额报表 FR-19） */
@Data
public class ReportDailyResponse implements Serializable {

    private Long id;
    private Long storeId;
    private Long barberId;
    private String bizDate;
    private String revenue;
    private int orderCount;
    private String avgPrice;
    private int noShowCount;

    public static ReportDailyResponse from(ReportDaily d) {
        ReportDailyResponse r = new ReportDailyResponse();
        r.setId(d.getId());
        r.setStoreId(d.getStoreId());
        r.setBarberId(d.getBarberId());
        r.setBizDate(d.getBizDate() == null ? null : d.getBizDate().toString());
        r.setRevenue(d.getRevenue().toPlainString());
        r.setOrderCount(d.getOrderCount());
        r.setAvgPrice(d.getAvgPrice().toPlainString());
        r.setNoShowCount(d.getNoShowCount());
        return r;
    }
}
