package com.jianai.report.application;

import com.jianai.common.cache.CacheService;
import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import com.jianai.common.security.RoleCode;
import com.jianai.report.domain.BarberPerformance;
import com.jianai.report.domain.DashboardSummary;
import com.jianai.report.domain.ReportDaily;
import com.jianai.report.domain.ReportDailyRepository;
import com.jianai.report.domain.ServiceCategoryShare;
import com.jianai.report.domain.TrendPoint;
import com.jianai.report.dto.BarberPerformanceResponse;
import com.jianai.report.dto.DashboardResponse;
import com.jianai.report.dto.ReportDailyResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 报表应用服务 —— FR-19/20/21 用例编排 + <b>C4 统计可视化</b> +
 * <b>C1 数据级隔离</b> + <b>ADR-007 缓存</b> 三个关注点的落点。
 *
 * <p><b>数据级过滤（RBAC 第 ③ 层）：</b>管理员看全域，店长只能看自己门店。
 * 收敛发生在{@link #visibleStoreIds()}——所有查询的门店条件都必须经过它，
 * 防止「某个新接口忘了加过滤」。
 *
 * <p><b>为什么看板走缓存而日报列表不走：</b>看板是高频热点读（店长每天打开
 * 很多次），且 ADR-007 明确「看板 Redis 缓存 5min」；日报列表多为对账/导出
 * 场景，要求看到最新结果，缓存反而造成困惑。缓存边界必须按<b>读写频率与
 * 一致性要求</b>逐个判断，不能一刀切。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportApplicationService {

    /** 缓存前缀（含门店维度，见 {@link #dashboardCacheKey}） */
    private static final String DASH_CACHE_PREFIX = "jianai:report:dash:";
    private static final String RANK_CACHE_PREFIX = "jianai:report:rank:";

    private final ReportDailyRepository reportDailyRepository;
    private final CacheService cacheService;

    // ==================== FR-21 经营看板 ====================

    /**
     * 经营看板：KPI + 趋势 + 占比。
     *
     * @param from 起始日期（含）
     * @param to   结束日期（含）
     * @param days 未显式指定区间时的默认天数（近 N 天）
     */
    @Transactional(readOnly = true)
    public DashboardResponse dashboard(LocalDate from, LocalDate to, Integer days) {
        LocalDate[] range = resolveRange(from, to, days);
        List<Long> storeIds = visibleStoreIds();
        String key = dashboardCacheKey(storeIds, range[0], range[1]);

        DashboardResponse cached = cacheService.getOrLoad(key, DashboardResponse.class,
                () -> computeDashboard(storeIds, range[0], range[1]));
        if (cached == null) {
            // 理论不会（computeDashboard 必返回对象），兜底避免空指针
            return computeDashboard(storeIds, range[0], range[1]);
        }
        return cached;
    }

    /** 实际计算（缓存未命中时执行；单独成方法便于单测与手工失效后重算） */
    private DashboardResponse computeDashboard(List<Long> storeIds, LocalDate from, LocalDate to) {
        List<ReportDaily> rows = reportDailyRepository.findStoreSummary(storeIds, from, to);

        // KPI：区间内全部汇总行的累加（客单价与爽约率按合计重算）
        DashboardSummary summary = rows.stream()
                .map(ReportDaily::toSummary)
                .reduce(DashboardSummary.empty(), DashboardSummary::plus);

        // 趋势：按日补零，保证 X 轴连续
        Map<LocalDate, Money> revenueByDate = new HashMap<>();
        Map<LocalDate, Integer> ordersByDate = new HashMap<>();
        for (ReportDaily r : rows) {
            revenueByDate.merge(r.getBizDate(), r.getRevenue(), Money::plus);
            ordersByDate.merge(r.getBizDate(), r.getOrderCount(), Integer::sum);
        }
        List<TrendPoint> trend = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            Money rev = revenueByDate.get(d);
            trend.add(rev == null
                    ? TrendPoint.zero(d)
                    : new TrendPoint(d, rev, ordersByDate.getOrDefault(d, 0)));
        }

        List<ServiceCategoryShare> shares =
                reportDailyRepository.aggregateCategoryShare(storeIds, from, to);

        return DashboardResponse.from(summary, trend, shares, from.toString(), to.toString());
    }

    // ==================== FR-20 技师业绩排行 ====================

    /**
     * 技师业绩排行（按营业额降序）。
     *
     * <p>排行基于<b>技师明细行</b>重新聚合：区间内同一技师多行累加，
     * 再由 {@link BarberPerformance#compareTo} 定序（全序，避免结果抖动）。
     */
    @Transactional(readOnly = true)
    public List<BarberPerformanceResponse> barberRank(LocalDate from, LocalDate to, Integer days) {
        LocalDate[] range = resolveRange(from, to, days);
        List<Long> storeIds = visibleStoreIds();
        String key = RANK_CACHE_PREFIX + String.join(",", storeIds.stream().map(String::valueOf).toList())
                + ":" + range[0] + ":" + range[1];

        // 显式声明 Supplier 类型：直接写 lambda 时编译器会把 T 推断成 Object
        Supplier<RankListHolder> loader =
                () -> new RankListHolder(computeBarberRank(storeIds, range[0], range[1]));
        RankListHolder holder = cacheService.getOrLoad(key, RankListHolder.class, loader);
        return holder == null ? List.of() : holder.items();
    }

    private List<BarberPerformanceResponse> computeBarberRank(List<Long> storeIds, LocalDate from, LocalDate to) {
        List<ReportDaily> rows = reportDailyRepository.findBarberDetail(storeIds, from, to);

        // 区间内按技师累加（明细行不含姓名，姓名需从技师表补 —— MVP 用「技师#{id}」兜底，
        // 正式实现应 JOIN t_br_barber 取真实姓名；此处保持模块零编译期依赖）
        Map<Long, Money> revenue = new HashMap<>();
        Map<Long, Integer> orders = new HashMap<>();
        Map<Long, Integer> noShows = new HashMap<>();
        for (ReportDaily r : rows) {
            Long bid = r.getBarberId();
            revenue.merge(bid, r.getRevenue(), Money::plus);
            orders.merge(bid, r.getOrderCount(), Integer::sum);
            noShows.merge(bid, r.getNoShowCount(), Integer::sum);
        }

        return revenue.keySet().stream()
                .map(bid -> new BarberPerformance(bid, barberName(bid), revenue.get(bid),
                        orders.getOrDefault(bid, 0), noShows.getOrDefault(bid, 0)))
                .sorted(Comparator.naturalOrder())
                .map(BarberPerformanceResponse::from)
                .toList();
    }

    // ==================== FR-19 营业额报表 ====================

    /** 日报列表（对账/导出用，不缓存） */
    @Transactional(readOnly = true)
    public List<ReportDailyResponse> dailyReport(LocalDate from, LocalDate to, Integer days) {
        LocalDate[] range = resolveRange(from, to, days);
        return reportDailyRepository.findStoreSummary(visibleStoreIds(), range[0], range[1]).stream()
                .map(ReportDailyResponse::from)
                .toList();
    }

    // ==================== J4 预计算（幂等） ====================

    /**
     * 预计算指定日期的日报（J4 定时任务 / 手工触发共用）。
     *
     * <p><b>幂等性由数据库保证：</b>{@code t_rpt_daily.uk_rpt_row_key}
     * （生成列，把 NULL 技师编码为 'S'）配合 {@code ON DUPLICATE KEY UPDATE}，
     * 同一天重跑只会覆盖，不会攒出重复行。
     *
     * <p><b>算完必须失效缓存：</b>否则看板会在 TTL 内继续显示旧数据——
     * 这是「预计算 + 缓存」组合最容易漏掉的一步。
     *
     * @return 写入/更新的行数
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public int refreshDaily(LocalDate bizDate) {
        LocalDate date = bizDate == null ? LocalDate.now().minusDays(1) : bizDate;
        List<ReportDaily> rows = reportDailyRepository.aggregateFromAppointments(date);
        int affected = 0;
        for (ReportDaily row : rows) {
            affected += reportDailyRepository.upsert(row);
        }
        // 无单的店也要落一行空日报，避免前端把「没数据」误读成「没算过」
        for (Long storeId : allStoreIds()) {
            boolean present = rows.stream().anyMatch(r -> storeId.equals(r.getStoreId()) && r.isStoreSummary());
            if (!present) {
                affected += reportDailyRepository.upsert(ReportDaily.empty(storeId, null, date));
            }
        }
        cacheService.evictByPrefix(DASH_CACHE_PREFIX);
        cacheService.evictByPrefix(RANK_CACHE_PREFIX);
        log.info("日报预计算完成 bizDate={} 行数={} 受影响={}", date, rows.size(), affected);
        return affected;
    }

    // ==================== 私有 ====================

    /**
     * 数据级过滤的唯一入口（RBAC 第 ③ 层）。
     *
     * <p>店长只返回自己的 storeId；管理员返回全部门店；
     * 其他角色（技师/顾客）无报表权限（接口层 {@code @PreAuthorize} 已拦，
     * 这里是纵深防御，防止将来新增接口忘记加注解）。
     */
    private List<Long> visibleStoreIds() {
        CurrentUser current = CurrentUserHolder.getOrAnonymous();
        if (current.isAdmin()) {
            return allStoreIds();
        }
        if (RoleCode.MANAGER.name().equals(current.role())) {
            if (current.storeId() == null) {
                log.warn("店长账号未绑定门店，报表返回空 userId={}", current.userId());
                throw new BizException(ErrorCode.FORBIDDEN, "账号未绑定门店，无法查看报表");
            }
            return List.of(current.storeId());
        }
        throw new BizException(ErrorCode.FORBIDDEN, "无权查看经营报表");
    }

    private List<Long> allStoreIds() {
        return reportDailyRepository.findAllStoreIds();
    }

    /** 日期区间解析：优先用显式区间，否则取近 N 天（默认 30） */
    private LocalDate[] resolveRange(LocalDate from, LocalDate to, Integer days) {
        if (from != null && to != null) {
            if (from.isAfter(to)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "起始日期不能晚于结束日期");
            }
            return new LocalDate[]{from, to};
        }
        int n = (days == null || days <= 0) ? 30 : Math.min(days, 365);
        return new LocalDate[]{LocalDate.now().minusDays(n - 1L), LocalDate.now()};
    }

    private String dashboardCacheKey(List<Long> storeIds, LocalDate from, LocalDate to) {
        return DASH_CACHE_PREFIX + String.join(",", storeIds.stream().map(String::valueOf).toList())
                + ":" + from + ":" + to;
    }

    /**
     * 技师姓名兜底。
     *
     * <p>MVP 阶段报表模块不引入 barber 的编译期依赖，姓名用占位；
     * 正式实现应在聚合 SQL 中 JOIN {@code t_br_barber} 取真实姓名
     * （见 {@link ReportDailyMapper#aggregateByStoreAndBarber} 的注释）。
     */
    private String barberName(Long barberId) {
        return "技师#" + barberId;
    }

    /**
     * 排行结果的缓存包装。
     *
     * <p>为什么需要它：Jackson 反序列化 {@code List<BarberPerformanceResponse>}
     * 时泛型会被擦除，缓存里取回来是 {@code List<Map>} 而非目标类型。
     * 包一层具体类型即可携带泛型信息——这是缓存复杂结构的标准做法。
     */
    public record RankListHolder(List<BarberPerformanceResponse> items) {
    }
}
