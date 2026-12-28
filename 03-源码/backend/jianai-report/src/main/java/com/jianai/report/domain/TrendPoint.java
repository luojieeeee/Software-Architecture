package com.jianai.report.domain;

import com.jianai.common.domain.Money;
import lombok.Getter;

import java.time.LocalDate;
import java.util.Objects;

/**
 * 趋势图的一个数据点（FR-21「趋势」）。
 *
 * <p>趋势图要求 X 轴<b>连续</b>：某天完全没有订单也必须补一个 0 值点，
 * 否则折线图会把断掉的那天跳过，看起来像「那天生意不错」。
 * 补零由应用层按日期区间生成，本类只负责承载单点。
 */
@Getter
public final class TrendPoint {

    private final LocalDate bizDate;
    private final Money revenue;
    private final int orderCount;

    public TrendPoint(LocalDate bizDate, Money revenue, int orderCount) {
        this.bizDate = Objects.requireNonNull(bizDate, "bizDate 必填");
        this.revenue = revenue == null ? Money.zero() : revenue;
        this.orderCount = Math.max(0, orderCount);
    }

    /** 空数据点（无单日补零） */
    public static TrendPoint zero(LocalDate bizDate) {
        return new TrendPoint(bizDate, Money.zero(), 0);
    }
}
