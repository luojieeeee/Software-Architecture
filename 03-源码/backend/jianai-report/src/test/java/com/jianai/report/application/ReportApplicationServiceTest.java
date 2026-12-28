package com.jianai.report.application;

import com.jianai.common.cache.CacheService;
import com.jianai.common.domain.Money;
import com.jianai.common.exception.BizException;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.RoleCode;
import com.jianai.report.domain.ReportDaily;
import com.jianai.report.domain.ReportDailyRepository;
import com.jianai.report.dto.BarberPerformanceResponse;
import com.jianai.report.dto.DashboardResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表应用服务单测 —— 重点是<b>数据级过滤</b>与<b>缓存行为</b>。
 *
 * <p>数据级过滤是安全边界，缓存是 NFR-02 的落点，两者都必须有断言：
 * 前者错了是越权（事故），后者错了是性能不达标（且难以在运行期察觉）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("报表应用服务")
class ReportApplicationServiceTest {

    private static final LocalDate D1 = LocalDate.of(2026, 10, 23);
    private static final LocalDate D2 = LocalDate.of(2026, 10, 24);

    @Mock
    private ReportDailyRepository repository;

    @Mock
    private CacheService cacheService;

    @InjectMocks
    private ReportApplicationService service;

    @BeforeEach
    void setUp() {
        // CacheService 是 Mock：默认返回 null，需显式让它「回源执行传入的 loader」。
        // loader 可能收到 null —— 因为 Mockito 在记录新 stub（when(...)）时
        // 会先用 null 参数真调一次 mock 方法，从而命中本 stub。这里必须容错，
        // 否则单测会在 stubbing 阶段就 NPE。
        when(cacheService.getOrLoad(any(), any(), any())).thenAnswer(inv -> {
            Supplier<?> loader = inv.getArgument(2);
            return loader == null ? null : loader.get();
        });
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void login(CurrentUser user) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, List.of());
        SecurityContextImpl ctx = new SecurityContextImpl(auth);
        SecurityContextHolder.setContext(ctx);
    }

    // ==================== 数据级过滤 ====================

    @Test
    @DisplayName("管理员：展开为全部在营门店")
    void adminSeesAllStores() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L, 2L, 3L));
        when(repository.findStoreSummary(anyList(), any(), any())).thenReturn(List.of());
        when(repository.aggregateCategoryShare(anyList(), any(), any())).thenReturn(List.of());

        service.dashboard(D1, D2, null);

        verify(repository).findStoreSummary(List.of(1L, 2L, 3L), D1, D2);
    }

    @Test
    @DisplayName("店长：只查自己门店（数据级第 ③ 层）")
    void managerSeesOwnStoreOnly() {
        login(new CurrentUser(2L, "manager01", RoleCode.MANAGER.name(), 1L, null, null, Set.of()));
        when(repository.findStoreSummary(anyList(), any(), any())).thenReturn(List.of());
        when(repository.aggregateCategoryShare(anyList(), any(), any())).thenReturn(List.of());

        service.dashboard(D1, D2, null);

        verify(repository).findStoreSummary(List.of(1L), D1, D2);
        verify(repository, never()).findAllStoreIds();
    }

    @Test
    @DisplayName("店长未绑定门店 → 403（不退化成「看全量」）")
    void managerWithoutStoreIsRejected() {
        login(new CurrentUser(2L, "manager01", RoleCode.MANAGER.name(), null, null, null, Set.of()));

        BizException ex = assertThrows(BizException.class, () -> service.dashboard(D1, D2, null));

        assertEquals(403, ex.getCode());
        verify(repository, never()).findStoreSummary(anyList(), any(), any());
    }

    @Test
    @DisplayName("顾客无报表权限 → 403（纵深防御：接口层注解之外的第二道）")
    void customerIsRejected() {
        login(new CurrentUser(9L, "customer01", RoleCode.CUSTOMER.name(), null, null, 4L, Set.of()));

        BizException ex = assertThrows(BizException.class, () -> service.dashboard(D1, D2, null));

        assertEquals(403, ex.getCode());
    }

    // ==================== 统计与趋势 ====================

    @Test
    @DisplayName("KPI 按区间汇总：客单价与爽约率按合计重算")
    void dashboardAggregates() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L));
        when(repository.findStoreSummary(anyList(), any(), any())).thenReturn(List.of(
                ReportDaily.of(1L, null, D1, Money.of(1000), 10, 0),
                ReportDaily.of(1L, null, D2, Money.of(1000), 10, 10)));
        when(repository.aggregateCategoryShare(anyList(), any(), any())).thenReturn(List.of());

        DashboardResponse resp = service.dashboard(D1, D2, null);

        assertEquals("2000.00", resp.getRevenue());
        assertEquals(20, resp.getOrderCount());
        assertEquals("100.00", resp.getAvgPrice());
        assertEquals(0.3333, resp.getNoShowRate(), 1e-4);
    }

    @Test
    @DisplayName("趋势补零：无单日也出数据点（折线图不断裂）")
    void trendFillsZeroDays() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L));
        // 只有 D1 有数据，D2/D3 无
        when(repository.findStoreSummary(anyList(), any(), any())).thenReturn(List.of(
                ReportDaily.of(1L, null, D1, Money.of(500), 5, 0)));
        when(repository.aggregateCategoryShare(anyList(), any(), any())).thenReturn(List.of());

        DashboardResponse resp = service.dashboard(D1, D1.plusDays(2), null);

        assertEquals(3, resp.getTrend().size(), "区间 3 天 → 3 个数据点");
        assertEquals("500.00", resp.getTrend().get(0).getRevenue());
        assertEquals("0.00", resp.getTrend().get(1).getRevenue(), "无单日补 0");
        assertEquals(0, resp.getTrend().get(1).getOrderCount());
    }

    @Test
    @DisplayName("区间非法（from > to）→ 400")
    void invalidRange() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));

        BizException ex = assertThrows(BizException.class, () -> service.dashboard(D2, D1, null));

        assertEquals(400, ex.getCode());
    }

    // ==================== 技师排行 ====================

    @Test
    @DisplayName("排行：区间内按技师累加后按营业额降序")
    void rankSortedByRevenue() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L));
        when(repository.findBarberDetail(anyList(), any(), any())).thenReturn(List.of(
                ReportDaily.of(1L, 4L, D1, Money.of(300), 3, 0),
                ReportDaily.of(1L, 4L, D2, Money.of(300), 3, 1),
                ReportDaily.of(1L, 5L, D1, Money.of(900), 9, 0)));

        List<BarberPerformanceResponse> rank = service.barberRank(D1, D2, null);

        assertEquals(2, rank.size());
        assertEquals(5L, rank.get(0).getBarberId(), "900 > 600");
        assertEquals("900.00", rank.get(0).getRevenue());
        assertEquals(4L, rank.get(1).getBarberId());
        assertEquals("600.00", rank.get(1).getRevenue(), "同技师两日累加");
        assertEquals("100.00", rank.get(1).getAvgPrice());
        assertEquals(1, rank.get(1).getNoShowCount());
    }

    // ==================== 缓存行为 ====================

    @Test
    @DisplayName("看板走缓存：命中时不查库")
    void dashboardUsesCache() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L));
        DashboardResponse prebuilt = DashboardResponse.from(
                com.jianai.report.domain.DashboardSummary.of(Money.of(100), 1, 0),
                List.of(), List.of(), D1.toString(), D2.toString());
        // 模拟缓存命中
        when(cacheService.getOrLoad(any(), eq(DashboardResponse.class), any())).thenReturn(prebuilt);

        DashboardResponse resp = service.dashboard(D1, D2, null);

        assertEquals("100.00", resp.getRevenue());
        verify(repository, never()).findStoreSummary(anyList(), any(), any());
    }

    @Test
    @DisplayName("重算日报后必须失效缓存（否则看板显示旧数据）")
    void refreshEvictsCache() {
        when(repository.aggregateFromAppointments(D1)).thenReturn(List.of(
                ReportDaily.of(1L, null, D1, Money.of(800), 8, 1)));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L, 2L));

        service.refreshDaily(D1);

        // 1 行真实数据（store 1）+ 1 行空日报（store 2 无单）
        verify(repository, times(2)).upsert(any());
        verify(cacheService).evictByPrefix("jianai:report:dash:");
        verify(cacheService).evictByPrefix("jianai:report:rank:");
    }

    @Test
    @DisplayName("无单门店也落空日报（区分「没数据」与「没算过」）")
    void refreshWritesEmptyRowForIdleStore() {
        when(repository.aggregateFromAppointments(D1)).thenReturn(List.of(
                ReportDaily.of(1L, null, D1, Money.of(800), 8, 1)));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L, 2L));

        service.refreshDaily(D1);

        // store 1 有数据 + store 2 空日报
        verify(repository, times(2)).upsert(any());
    }

    @Test
    @DisplayName("默认区间：未传参数时取近 30 天")
    void defaultRange() {
        login(new CurrentUser(1L, "admin", RoleCode.ADMIN.name(), null, null, null, Set.of()));
        when(repository.findAllStoreIds()).thenReturn(List.of(1L));
        when(repository.findStoreSummary(anyList(), any(), any())).thenReturn(List.of());
        when(repository.aggregateCategoryShare(anyList(), any(), any())).thenReturn(List.of());

        DashboardResponse resp = service.dashboard(null, null, null);

        LocalDate from = LocalDate.parse(resp.getFrom());
        LocalDate to = LocalDate.parse(resp.getTo());
        assertEquals(30, java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1);
        assertTrue(!to.isAfter(LocalDate.now()));
    }
}
