package com.jianai.report.domain;

import com.jianai.common.domain.Money;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 服务品类销售占比（FR-21「占比」，环形图数据源）。
 *
 * <p><b>占比用「对总营收的比例」而非「对总单量的比例」：</b>
 * 洗剪吹 30 元 10 单与烫染 300 元 1 单，单量占比 91% : 9%，
 * 但营收占比 50% : 50%——后者才是老板关心的「钱从哪来」。
 */
@Getter
public final class ServiceCategoryShare {

    private final Long categoryId;
    private final String categoryName;
    private final Money revenue;
    private final int orderCount;
    private final double ratio;

    public ServiceCategoryShare(Long categoryId, String categoryName,
                                Money revenue, int orderCount, Money totalRevenue) {
        this.categoryId = categoryId;
        this.categoryName = categoryName == null ? "未分类" : categoryName;
        this.revenue = revenue == null ? Money.zero() : revenue;
        this.orderCount = Math.max(0, orderCount);
        BigDecimal total = totalRevenue == null ? BigDecimal.ZERO : totalRevenue.amount();
        this.ratio = total.signum() == 0
                ? 0.0
                : this.revenue.amount()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(total, 2, RoundingMode.HALF_UP)
                        .doubleValue();
    }
}
