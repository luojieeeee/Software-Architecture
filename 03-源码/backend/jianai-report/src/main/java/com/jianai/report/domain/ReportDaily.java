package com.jianai.report.domain;

import com.jianai.common.domain.Money;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 日报预计算行（FR-19/FR-21 的数据底座，对应 ADR-007「报表预计算」）。
 *
 * <p><b>两类行共存于同一张表：</b>
 * <ul>
 *   <li><b>门店汇总行</b>：{@code barberId == null} —— 看板默认读这类行</li>
 *   <li><b>技师明细行</b>：{@code barberId != null} —— 技师业绩排行读这类行</li>
 * </ul>
 * 用 NULL 而非 0 表示汇总，可直接命中 {@code uk_store_barber_date}
 * 唯一索引，避免「技师 id=0 的幽灵行」。
 *
 * <p><b>幂等由唯一索引保证：</b>J4 每日 02:00 重跑时走
 * {@code INSERT ... ON DUPLICATE KEY UPDATE}，重复执行结果一致
 * （见 06-运行架构视图 J4「重跑覆盖」）。
 */
@Getter
public final class ReportDaily {

    private Long id;
    private final Long storeId;
    private final Long barberId;
    private final LocalDate bizDate;
    private final Money revenue;
    private final int orderCount;
    private final Money avgPrice;
    private final int noShowCount;

    private ReportDaily(Long id, Long storeId, Long barberId, LocalDate bizDate,
                        Money revenue, int orderCount, int noShowCount) {
        this.id = id;
        this.storeId = Objects.requireNonNull(storeId, "storeId 必填");
        this.barberId = barberId;
        this.bizDate = Objects.requireNonNull(bizDate, "bizDate 必填");
        this.revenue = revenue == null ? Money.zero() : revenue;
        this.orderCount = Math.max(0, orderCount);
        this.noShowCount = Math.max(0, noShowCount);
        this.avgPrice = this.orderCount == 0
                ? Money.zero()
                : new Money(this.revenue.amount()
                        .divide(BigDecimal.valueOf(this.orderCount), 2, RoundingMode.HALF_UP));
    }

    /** 由 J4 预计算结果构建（客单价由本类派生） */
    public static ReportDaily of(Long storeId, Long barberId, LocalDate bizDate,
                                 Money revenue, int orderCount, int noShowCount) {
        return new ReportDaily(null, storeId, barberId, bizDate, revenue, orderCount, noShowCount);
    }

    /** 从持久化状态还原（供基础设施层装配） */
    public static ReportDaily restore(Long id, Long storeId, Long barberId, LocalDate bizDate,
                                      Money revenue, int orderCount, Money avgPrice, int noShowCount) {
        ReportDaily r = new ReportDaily(id, storeId, barberId, bizDate, revenue, orderCount, noShowCount);
        // avgPrice 落库值优先（历史数据可能与当前口径算出的不一致，以库内事实为准）
        if (avgPrice != null) {
            r.avgPriceOverride = avgPrice;
        }
        return r;
    }

    /** 无单日的空日报（也写入库，避免前端「这天没数据」和「没算过」分不清） */
    public static ReportDaily empty(Long storeId, Long barberId, LocalDate bizDate) {
        return new ReportDaily(null, storeId, barberId, bizDate, Money.zero(), 0, 0);
    }

    /** 门店汇总行标记 */
    public boolean isStoreSummary() {
        return barberId == null;
    }

    /**
     * 多日汇总（周/月/季）：营收与订单量相加，客单价按合计重算。
     *
     * <p><b>汇总行没有「某一天」的语义</b>，但本类的 {@code bizDate} 非空，
     * 因此沿用 {@code this.bizDate} 作为区间的<b>起始日</b>（调用方取区间内的
     * 最早一行做被加数即可）。这比把 bizDate 改成可空更省心——可空会让
     * 每个读它的方法都要判空。
     */
    public ReportDaily plus(ReportDaily other) {
        if (other == null) {
            return this;
        }
        return new ReportDaily(null, this.storeId, this.barberId, this.bizDate,
                this.revenue.plus(other.revenue),
                this.orderCount + other.orderCount,
                this.noShowCount + other.noShowCount);
    }

    public DashboardSummary toSummary() {
        return DashboardSummary.of(revenue, orderCount, noShowCount);
    }

    /**
     * 落库值覆写（仅 {@link #restore} 使用）。
     *
     * <p>为什么需要它：客单价的舍入规则若日后调整，历史行的 avgPrice
     * 与「按新规则重算」的结果可能差 1 分钱。报表以<b>当时落库的事实</b>为准，
     * 不静默改写历史。
     */
    private Money avgPriceOverride;

    public Money getAvgPrice() {
        return avgPriceOverride == null ? avgPrice : avgPriceOverride;
    }

    void assignId(Long id) {
        this.id = id;
    }
}
