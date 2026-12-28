package com.jianai.report.domain;

import com.jianai.common.domain.Money;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 技师业绩排行条目（FR-20）。
 *
 * <p><b>排序口径（必须与产品定义一致，否则排行会「看起来不对」）：</b>
 * 先按营业额降序，营业额相同再按订单量降序，最后按技师 id 升序兜底——
 * 兜底项保证排序是<b>全序</b>而非偏序，避免同一份数据两次查询顺序不同。
 *
 * <p><b>为什么技师姓名直接落在报表模型里：</b>排行榜是<b>展示投影</b>，
 * 若只返回 barberId，前端还要再发 N 次请求补名字（N+1 查询）。
 * 报表模块用 SQL JOIN 一次性取回，这是报表场景的标准取舍。
 */
@Getter
public final class BarberPerformance implements Comparable<BarberPerformance> {

    private final Long barberId;
    private final String barberName;
    private final Money revenue;
    private final int orderCount;
    private final Money avgPrice;
    private final int noShowCount;

    public BarberPerformance(Long barberId, String barberName,
                             Money revenue, int orderCount, int noShowCount) {
        this.barberId = Objects.requireNonNull(barberId, "barberId 必填");
        this.barberName = barberName == null ? "" : barberName;
        this.revenue = revenue == null ? Money.zero() : revenue;
        this.orderCount = Math.max(0, orderCount);
        this.noShowCount = Math.max(0, noShowCount);
        this.avgPrice = this.orderCount == 0
                ? Money.zero()
                : new Money(this.revenue.amount()
                        .divide(BigDecimal.valueOf(this.orderCount), 2, RoundingMode.HALF_UP));
    }

    @Override
    public int compareTo(BarberPerformance other) {
        int byRevenue = other.revenue.amount().compareTo(this.revenue.amount());
        if (byRevenue != 0) {
            return byRevenue;
        }
        int byOrders = Integer.compare(other.orderCount, this.orderCount);
        if (byOrders != 0) {
            return byOrders;
        }
        return Long.compare(this.barberId, other.barberId);
    }
}
