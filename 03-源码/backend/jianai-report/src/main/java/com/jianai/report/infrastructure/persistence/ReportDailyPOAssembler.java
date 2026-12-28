package com.jianai.report.infrastructure.persistence;

import com.jianai.common.domain.Money;
import com.jianai.report.domain.ReportDaily;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

/**
 * ReportDaily ⇄ PO 转换器。
 *
 * <p>Money ⇄ BigDecimal 的转换只发生在本类（基础设施边界）：
 * 领域层只见 Money（类型级非负 + 固定 2 位小数），数据库只见 DECIMAL。
 */
@Repository
public class ReportDailyPOAssembler {

    /** PO → 领域（读路径） */
    public ReportDaily toDomain(ReportDailyPO po) {
        return ReportDaily.restore(
                po.getId(),
                po.getStoreId(),
                po.getBarberId(),
                po.getBizDate(),
                money(po.getRevenue()),
                po.getOrderCount() == null ? 0 : po.getOrderCount(),
                money(po.getAvgPrice()),
                po.getNoShowCount() == null ? 0 : po.getNoShowCount());
    }

    /** 领域 → PO（写路径：avgPrice 由领域算好后落库，供前端直接读） */
    public ReportDailyPO toNewPO(ReportDaily daily) {
        ReportDailyPO po = new ReportDailyPO();
        po.setStoreId(daily.getStoreId());
        po.setBarberId(daily.getBarberId());
        po.setBizDate(daily.getBizDate());
        po.setRevenue(daily.getRevenue().amount());
        po.setOrderCount(daily.getOrderCount());
        po.setAvgPrice(daily.getAvgPrice().amount());
        po.setNoShowCount(daily.getNoShowCount());
        po.setVersion(0);
        po.setDeleted(0);
        return po;
    }

    private Money money(BigDecimal value) {
        return value == null ? Money.zero() : new Money(value);
    }
}
