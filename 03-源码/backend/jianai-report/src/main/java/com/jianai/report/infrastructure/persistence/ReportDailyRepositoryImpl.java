package com.jianai.report.infrastructure.persistence;

import com.jianai.common.domain.Money;
import com.jianai.report.domain.ReportDaily;
import com.jianai.report.domain.ReportDailyRepository;
import com.jianai.report.domain.ServiceCategoryShare;
import com.jianai.report.infrastructure.persistence.ReportDailyMapper.CategoryShareRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 日报仓储实现。
 *
 * <p><b>这里出现跨模块 SQL（t_ap_appointment / t_sv_service_item）是刻意的：</b>
 * 报表是「读侧投影」，用一条聚合 SQL 从业务表算统计值，比调用各模块的
 * application 服务把全量数据拉进内存再聚合快一个数量级；也让 report
 * 不引入任何业务模块的编译期依赖（避免 report 成为依赖汇聚点）。
 * 代价是「改了业务表字段要同步改这条 SQL」，用 V12 的集成测试覆盖。
 */
@Repository
@RequiredArgsConstructor
public class ReportDailyRepositoryImpl implements ReportDailyRepository {

    private final ReportDailyMapper reportDailyMapper;
    private final ReportDailyPOAssembler assembler;

    @Override
    public List<ReportDaily> findStoreSummary(List<Long> storeIds, LocalDate from, LocalDate to) {
        return reportDailyMapper.selectStoreSummary(storeIds, from, to).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public List<ReportDaily> findBarberDetail(List<Long> storeIds, LocalDate from, LocalDate to) {
        return reportDailyMapper.selectBarberDetail(storeIds, from, to).stream()
                .map(assembler::toDomain)
                .toList();
    }

    @Override
    public int upsert(ReportDaily daily) {
        return reportDailyMapper.upsert(assembler.toNewPO(daily));
    }

    @Override
    public List<ReportDaily> aggregateFromAppointments(LocalDate bizDate) {
        return reportDailyMapper.aggregateByStoreAndBarber(bizDate).stream()
                // 聚合 SQL 已算好 revenue / orderCount / noShowCount，
                // 但 avgPrice 由领域层按统一口径派生，避免 SQL 里再写一遍除法
                .map(po -> ReportDaily.of(
                        po.getStoreId(),
                        po.getBarberId(),
                        po.getBizDate(),
                        money(po.getRevenue()),
                        po.getOrderCount() == null ? 0 : po.getOrderCount(),
                        po.getNoShowCount() == null ? 0 : po.getNoShowCount()))
                .toList();
    }

    @Override
    public List<ServiceCategoryShare> aggregateCategoryShare(List<Long> storeIds, LocalDate from, LocalDate to) {
        List<CategoryShareRow> rows = reportDailyMapper.selectCategoryShare(storeIds, from, to);
        BigDecimal total = rows.stream()
                .map(r -> r.getRevenue() == null ? BigDecimal.ZERO : r.getRevenue())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Money totalMoney = new Money(total);
        return rows.stream()
                .map(r -> new ServiceCategoryShare(
                        r.getCategoryId(),
                        r.getCategoryName(),
                        money(r.getRevenue()),
                        r.getOrderCount() == null ? 0 : r.getOrderCount(),
                        totalMoney))
                .toList();
    }

    @Override
    public List<Long> findAllStoreIds() {
        return reportDailyMapper.selectAllStoreIds();
    }

    private Money money(BigDecimal value) {
        return value == null ? Money.zero() : new Money(value);
    }
}
