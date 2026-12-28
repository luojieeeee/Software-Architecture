package com.jianai.report.controller;

import com.jianai.common.result.Result;
import com.jianai.report.application.ReportApplicationService;
import com.jianai.report.dto.BarberPerformanceResponse;
import com.jianai.report.dto.DashboardResponse;
import com.jianai.report.dto.ReportDailyResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 经营报表 REST 接口（FR-19/20/21）。
 *
 * <p><b>权限码（RBAC 第 ② 层）：</b>仅 ADMIN / MANAGER 持有
 * {@code report:read} 与 {@code report:refresh}（见 V12 播种）；
 * 数据级过滤（店长限本店）在 Service 层叠加（第 ③ 层）。
 *
 * <p><b>查询参数用 {@code from/to/days} 而非「预设枚举」：</b>
 * 前端既要「近 7 天」这种快捷入口，也要「导出上季度」这类自定义区间。
 * 两者不冲突：都不传时按 {@code days} 默认 30 天，传了就按区间查。
 */
@RestController
@RequestMapping("/api/v1/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportApplicationService reportApplicationService;

    /** 经营看板：KPI + 趋势 + 占比（FR-21，走 Redis 缓存） */
    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('report:read')")
    public Result<DashboardResponse> dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer days) {
        return Result.ok(reportApplicationService.dashboard(from, to, days));
    }

    /** 技师业绩排行（FR-20） */
    @GetMapping("/barber-rank")
    @PreAuthorize("hasAuthority('report:read')")
    public Result<List<BarberPerformanceResponse>> barberRank(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer days) {
        return Result.ok(reportApplicationService.barberRank(from, to, days));
    }

    /** 营业额日报列表（FR-19，对账/导出用，不缓存） */
    @GetMapping("/daily")
    @PreAuthorize("hasAuthority('report:read')")
    public Result<List<ReportDailyResponse>> daily(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer days) {
        return Result.ok(reportApplicationService.dailyReport(from, to, days));
    }

    /**
     * 手工触发日报预计算（J4 的按需入口）。
     *
     * <p>为什么要有它：定时任务一天只跑一次，演示与补数据时不能干等；
     * 且 J4 失败后需要人工重试入口。它复用 {@code refreshDaily}，
     * 与定时任务走完全相同的幂等路径。
     */
    @PostMapping("/daily/refresh")
    @PreAuthorize("hasAuthority('report:refresh')")
    public Result<Integer> refresh(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate) {
        return Result.ok(reportApplicationService.refreshDaily(bizDate));
    }
}
