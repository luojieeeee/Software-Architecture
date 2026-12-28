package com.jianai.report.domain;

import com.jianai.common.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 报表领域模型单测 —— 重点是<b>统计口径</b>。
 *
 * <p>口径是最容易被悄悄改坏的东西：改一行 SQL、换个舍入模式，
 * 看板数字就对不上了，而且没人能通过「页面看起来对不对」发现。
 * 因此每个派生值（客单价、爽约率、占比、排序）都有独立断言。
 */
@DisplayName("报表领域模型")
class ReportDailyTest {

    private static final LocalDate D = LocalDate.of(2026, 10, 24);

    // ==================== DashboardSummary ====================

    @Nested
    @DisplayName("看板 KPI 口径")
    class Summary {

        @Test
        @DisplayName("客单价 = 营业额 / 订单量（4 位精度保留 2 位）")
        void avgPrice() {
            DashboardSummary s = DashboardSummary.of(Money.of("1000.00"), 4, 0);

            assertEquals(Money.of("250.00"), s.getAvgPrice());
            assertEquals(Money.of("1000.00"), s.getRevenue());
            assertEquals(4, s.getOrderCount());
        }

        @Test
        @DisplayName("无订单时客单价为 0（不除零、不抛异常）")
        void avgPriceZeroOrders() {
            DashboardSummary s = DashboardSummary.of(Money.zero(), 0, 0);

            assertEquals(Money.zero(), s.getAvgPrice());
        }

        @Test
        @DisplayName("除不尽时四舍五入到分：100 / 3 = 33.33")
        void avgPriceRounds() {
            DashboardSummary s = DashboardSummary.of(Money.of("100.00"), 3, 0);

            assertEquals(Money.of("33.33"), s.getAvgPrice());
        }

        @Test
        @DisplayName("爽约率 = 爽约数 / (完成数 + 爽约数)，取消单不入分母")
        void noShowRate() {
            DashboardSummary s = DashboardSummary.of(Money.of(300), 7, 3);

            assertEquals(0.3, s.getNoShowRate(), 1e-9, "3 / (7+3) = 30%");
        }

        @Test
        @DisplayName("空报表：全 0 且爽约率 0（不出现 NaN）")
        void emptySummary() {
            DashboardSummary s = DashboardSummary.empty();

            assertEquals(Money.zero(), s.getRevenue());
            assertEquals(0, s.getOrderCount());
            assertEquals(0.0, s.getNoShowRate());
        }

        @Test
        @DisplayName("汇总：营收与订单相加，比率按合计重算（不对比率取平均）")
        void plus() {
            DashboardSummary a = DashboardSummary.of(Money.of(1000), 10, 0);
            DashboardSummary b = DashboardSummary.of(Money.of(1000), 10, 10);

            DashboardSummary sum = a.plus(b);

            assertEquals(Money.of(2000), sum.getRevenue());
            assertEquals(20, sum.getOrderCount());
            assertEquals(10, sum.getNoShowCount());
            assertEquals(0.3333, sum.getNoShowRate(), 1e-4, "10/(20+10)=33.33%，而非 (0+50%)/2");
        }

        @Test
        @DisplayName("负数入参被夹到 0（防御脏数据）")
        void negativeClamped() {
            DashboardSummary s = DashboardSummary.of(Money.of(100), -5, -2);

            assertEquals(0, s.getOrderCount());
            assertEquals(0, s.getNoShowCount());
        }
    }

    // ==================== ReportDaily ====================

    @Nested
    @DisplayName("日报行")
    class Daily {

        @Test
        @DisplayName("门店汇总行：barberId 为 null")
        void storeSummaryRow() {
            ReportDaily r = ReportDaily.of(1L, null, D, Money.of(500), 5, 1);

            assertTrue(r.isStoreSummary());
            assertEquals(Money.of("100.00"), r.getAvgPrice());
        }

        @Test
        @DisplayName("技师明细行：barberId 非空")
        void barberRow() {
            ReportDaily r = ReportDaily.of(1L, 4L, D, Money.of(300), 3, 0);

            assertTrue(!r.isStoreSummary());
            assertEquals(4L, r.getBarberId());
        }

        @Test
        @DisplayName("无单日写空日报（区别于「没算过」）")
        void emptyDaily() {
            ReportDaily r = ReportDaily.empty(1L, null, D);

            assertEquals(Money.zero(), r.getRevenue());
            assertEquals(0, r.getOrderCount());
            assertEquals(Money.zero(), r.getAvgPrice());
        }

        @Test
        @DisplayName("必填参数校验：storeId / bizDate 不可为 null")
        void requiredArgs() {
            assertThrows(NullPointerException.class, () -> ReportDaily.of(null, null, D, Money.zero(), 0, 0));
            assertThrows(NullPointerException.class, () -> ReportDaily.of(1L, null, null, Money.zero(), 0, 0));
        }

        @Test
        @DisplayName("多日汇总：客单价按合计重算")
        void plus() {
            ReportDaily a = ReportDaily.of(1L, null, D, Money.of(300), 3, 0);
            ReportDaily b = ReportDaily.of(1L, null, D.plusDays(1), Money.of(500), 5, 2);

            ReportDaily sum = a.plus(b);

            assertEquals(Money.of(800), sum.getRevenue());
            assertEquals(8, sum.getOrderCount());
            assertEquals(Money.of("100.00"), sum.getAvgPrice());
            assertEquals(2, sum.getNoShowCount());
        }

        @Test
        @DisplayName("restore 以库内 avgPrice 为准（不静默改写历史）")
        void restoreKeepsStoredAvgPrice() {
            ReportDaily r = ReportDaily.restore(9L, 1L, null, D,
                    Money.of(100), 3, Money.of("33.00"), 0);

            assertEquals(Money.of("33.00"), r.getAvgPrice(), "库内 33.00 优先于重算的 33.33");
            assertEquals(9L, r.getId());
        }
    }

    // ==================== 技师排行 ====================

    @Nested
    @DisplayName("技师业绩排行")
    class Ranking {

        @Test
        @DisplayName("按营业额降序")
        void sortByRevenue() {
            BarberPerformance low = new BarberPerformance(1L, "技师A", Money.of(500), 5, 0);
            BarberPerformance high = new BarberPerformance(2L, "技师B", Money.of(900), 9, 0);

            List<BarberPerformance> sorted = new java.util.ArrayList<>(List.of(low, high));
            sorted.sort(null);

            assertEquals(2L, sorted.get(0).getBarberId());
            assertEquals(Money.of("100.00"), sorted.get(0).getAvgPrice());
        }

        @Test
        @DisplayName("营业额相同 → 订单量降序 → 技师 id 升序（全序，避免两次查询结果顺序不同）")
        void stableTotalOrder() {
            BarberPerformance a = new BarberPerformance(5L, "A", Money.of(300), 3, 0);
            BarberPerformance b = new BarberPerformance(2L, "B", Money.of(300), 3, 0);
            BarberPerformance c = new BarberPerformance(2L, "C", Money.of(300), 4, 0);

            List<BarberPerformance> sorted = new java.util.ArrayList<>(List.of(a, b, c));
            sorted.sort(null);

            assertEquals(4, sorted.get(0).getOrderCount(), "订单多者在前");
            assertEquals(2L, sorted.get(1).getBarberId(), "其余按 id 升序");
            assertEquals(5L, sorted.get(2).getBarberId());
        }
    }

    // ==================== 占比与趋势 ====================

    @Nested
    @DisplayName("占比与趋势")
    class Share {

        @Test
        @DisplayName("占比按营收而非单量：洗剪吹 10 单 vs 烫染 1 单 → 各 50%")
        void ratioByRevenue() {
            ServiceCategoryShare cheap = new ServiceCategoryShare(1L, "洗剪吹",
                    Money.of(300), 10, Money.of(600));
            ServiceCategoryShare costly = new ServiceCategoryShare(2L, "烫染",
                    Money.of(300), 1, Money.of(600));

            assertEquals(50.0, cheap.getRatio(), 1e-9);
            assertEquals(50.0, costly.getRatio(), 1e-9);
            assertEquals(10, cheap.getOrderCount(), "单量差异不影响占比");
        }

        @Test
        @DisplayName("总营收为 0 时占比为 0（不除零）")
        void ratioZeroTotal() {
            ServiceCategoryShare s = new ServiceCategoryShare(1L, "洗剪吹",
                    Money.zero(), 0, Money.zero());

            assertEquals(0.0, s.getRatio());
        }

        @Test
        @DisplayName("趋势点补零：无单日也是数据点（折线图不能断）")
        void trendZeroPoint() {
            TrendPoint p = TrendPoint.zero(D);

            assertEquals(D, p.getBizDate());
            assertEquals(Money.zero(), p.getRevenue());
            assertEquals(0, p.getOrderCount());
        }

        @Test
        @DisplayName("品类名为空时兜底「未分类」")
        void fallbackCategoryName() {
            ServiceCategoryShare s = new ServiceCategoryShare(null, null, Money.of(100), 1, Money.of(100));

            assertEquals("未分类", s.getCategoryName());
            assertEquals(100.0, s.getRatio());
        }
    }

    // ==================== 口径常量 ====================

    @Test
    @DisplayName("统计口径常量：完成=3 计营收，爽约=5 计爽约")
    void criteria() {
        assertEquals(3, ReportCriteria.STATUS_COMPLETED);
        assertEquals(5, ReportCriteria.STATUS_NO_SHOW);
        assertEquals(4, ReportCriteria.EXCLUDED_STATUSES.length);
        assertEquals(BigDecimal.valueOf(2), BigDecimal.valueOf(ReportCriteria.SCALE));
    }
}
