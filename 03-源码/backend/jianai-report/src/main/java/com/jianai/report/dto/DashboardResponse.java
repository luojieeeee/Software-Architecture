package com.jianai.report.dto;

import com.jianai.report.domain.DashboardSummary;
import com.jianai.report.domain.ServiceCategoryShare;
import com.jianai.report.domain.TrendPoint;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 经营看板返回体（FR-21：KPI + 趋势 + 占比）。
 *
 * <p><b>金额一律以字符串返回（"1234.00"）而非数字：</b>
 * JSON 数字在 JavaScript 里是双精度浮点，{@code 1234.00} 传输没问题，
 * 但分转元、累加等前端运算可能引入 0.000000001 级误差，最终展示成
 * 「¥1234.000000001」。金额走字符串是支付类系统的通行做法。
 */
@Data
public class DashboardResponse implements Serializable {

    private String revenue;
    private int orderCount;
    private String avgPrice;
    private int noShowCount;
    private double noShowRate;

    /** 趋势（按日期升序，无单日补 0） */
    private List<TrendPointResponse> trend;

    /** 服务品类占比（按营收降序） */
    private List<CategoryShareResponse> categoryShares;

    /** 统计区间，便于前端标题显示「2026-10-01 ~ 2026-10-24」 */
    private String from;
    private String to;

    public static DashboardResponse from(DashboardSummary summary,
                                         List<TrendPoint> trend,
                                         List<ServiceCategoryShare> shares,
                                         String from, String to) {
        DashboardResponse r = new DashboardResponse();
        r.setRevenue(summary.getRevenue().toPlainString());
        r.setOrderCount(summary.getOrderCount());
        r.setAvgPrice(summary.getAvgPrice().toPlainString());
        r.setNoShowCount(summary.getNoShowCount());
        r.setNoShowRate(summary.getNoShowRate());
        r.setTrend(trend == null ? List.of() : trend.stream().map(TrendPointResponse::from).toList());
        r.setCategoryShares(shares == null ? List.of() : shares.stream().map(CategoryShareResponse::from).toList());
        r.setFrom(from);
        r.setTo(to);
        return r;
    }
}
