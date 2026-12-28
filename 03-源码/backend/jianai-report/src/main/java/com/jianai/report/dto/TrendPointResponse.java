package com.jianai.report.dto;

import com.jianai.report.domain.TrendPoint;
import lombok.Data;

import java.io.Serializable;

/** 趋势图数据点（无单日补 0，保证 X 轴连续） */
@Data
public class TrendPointResponse implements Serializable {

    private String bizDate;
    private String revenue;
    private int orderCount;

    public static TrendPointResponse from(TrendPoint p) {
        TrendPointResponse r = new TrendPointResponse();
        r.setBizDate(p.getBizDate().toString());
        r.setRevenue(p.getRevenue().toPlainString());
        r.setOrderCount(p.getOrderCount());
        return r;
    }
}
