package com.jianai.report.job;

import com.jianai.report.application.ReportApplicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * J4 —— T+1 日报预计算（06-运行架构视图 §6.7）。
 *
 * <p><b>为什么是 T+1 而不是实时：</b>昨日及以前的数据不会再变（预约状态
 * 已终态化），预计算一次可把 N 次聚合降为 1 次读，稳定满足 NFR-02
 * （看板 P95 ≤ 500ms）。当日实时数据由看板接口的少量实时聚合补充。
 *
 * <p><b>幂等设计（重复执行结果一致）：</b>唯一键
 * {@code t_rpt_daily.uk_rpt_row_key} + {@code ON DUPLICATE KEY UPDATE}，
 * 重跑即覆盖。因此即使定时器多实例并发触发，也不会产生重复行。
 *
 * <p><b>异常必须吞掉：</b>一个定时任务抛异常会导致该调度线程上的后续任务
 * 全部跳过（Spring 默认行为）。报表算失败只影响看板数据新鲜度，
 * 绝不能牵连 J1/J2/J3 等与交易正确性相关的任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportDailyJob {

    private final ReportApplicationService reportApplicationService;

    /** 每日 02:00 计算前一天（业务低峰，避开营业时段） */
    @Scheduled(cron = "${jianai.job.report-daily.cron:0 0 2 * * ?}")
    public void run() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        try {
            int affected = reportApplicationService.refreshDaily(yesterday);
            log.info("J4 日报预计算完成 bizDate={} 受影响行数={}", yesterday, affected);
        } catch (Exception e) {
            // 只记日志不抛出：避免影响同线程上的其他定时任务
            log.error("J4 日报预计算失败 bizDate={}（不影响其他定时任务，可手工触发重试）",
                    yesterday, e);
        }
    }
}
