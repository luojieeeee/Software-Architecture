package com.jianai.report.domain;

import com.jianai.common.domain.Money;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 经营看板 KPI 概览（FR-21）。
 *
 * <p><b>为什么是「只读模型」而非聚合根：</b>报表数据是<b>已有事实的投影</b>——
 * 它由预约、支付等业务数据算出来，本身不产生新的业务事实，也没有状态机
 * 与不变式需要守护。强行建模成聚合根会带来「聚合根改了要不要发事件」之类的
 * 伪问题。因此本类是值语义的只读快照。
 *
 * <p><b>统计口径（口径必须写死在一处，否则前后端对不上账）：</b>
 * <pre>
 *   营业额 revenue      = SUM(pay_amount) WHERE status = COMPLETED(3)
 *   订单量 orderCount   = COUNT(*)        WHERE status = COMPLETED(3)
 *   客单价 avgPrice     = revenue / orderCount（除不尽时向下取 2 位）
 *   爽约数 noShowCount  = COUNT(*)        WHERE status = NO_SHOW(5)
 *   爽约率 noShowRate   = noShowCount / (orderCount + noShowCount)
 * </pre>
 * 取消单（CANCELED）既不计入营收也不计入爽约——它是「未发生的交易」。
 */
@Getter
public final class DashboardSummary {

    private final Money revenue;
    private final int orderCount;
    private final Money avgPrice;
    private final int noShowCount;
    private final double noShowRate;

    private DashboardSummary(Money revenue, int orderCount, int noShowCount) {
        this.revenue = revenue == null ? Money.zero() : revenue;
        this.orderCount = Math.max(0, orderCount);
        this.noShowCount = Math.max(0, noShowCount);
        this.avgPrice = this.orderCount == 0
                ? Money.zero()
                : new Money(this.revenue.amount()
                        .divide(BigDecimal.valueOf(this.orderCount), 2, RoundingMode.HALF_UP));
        int total = this.orderCount + this.noShowCount;
        this.noShowRate = total == 0
                ? 0.0
                : Math.round(this.noShowCount * 10000.0 / total) / 10000.0;
    }

    /** 由原始统计值构建（客单价与爽约率由本类统一派生，调用方不许自己算） */
    public static DashboardSummary of(Money revenue, int orderCount, int noShowCount) {
        return new DashboardSummary(revenue, orderCount, noShowCount);
    }

    /** 空报表（查无数据时返回它，而不是 null——避免前端到处判空） */
    public static DashboardSummary empty() {
        return new DashboardSummary(Money.zero(), 0, 0);
    }

    /** 多日/多店汇总：营收与订单量直接相加，比率按合计重算（不可对比率取平均） */
    public DashboardSummary plus(DashboardSummary other) {
        if (other == null) {
            return this;
        }
        return new DashboardSummary(
                this.revenue.plus(other.revenue),
                this.orderCount + other.orderCount,
                this.noShowCount + other.noShowCount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DashboardSummary other)) {
            return false;
        }
        return orderCount == other.orderCount
                && noShowCount == other.noShowCount
                && Objects.equals(revenue, other.revenue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(revenue, orderCount, noShowCount);
    }
}
