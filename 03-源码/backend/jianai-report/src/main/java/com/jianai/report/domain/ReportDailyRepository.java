package com.jianai.report.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * 日报仓储端口（report 模块对持久化的唯一出口）。
 *
 * <p><b>为什么「读」与「写」放在同一个端口：</b>本模块是<b>报表生产者兼消费者</b>——
 * J4 定时任务写（预计算），看板接口读。拆成 Reader/Writer 两个接口只是
 * 增加文件数量，没有换来任何依赖方向上的收益。
 *
 * <p><b>为什么没有「跨模块调用 appointment 接口」：</b>报表需要的是
 * 「按门店/技师/日期聚合后的统计值」，用一条聚合 SQL 从
 * {@code t_ap_appointment} 直接算出来即可。若改成调用 appointment 的
 * application 服务，就得把全量预约拉到内存再聚合——既慢又让 report
 * 成为依赖汇聚点（所有模块都可能被它依赖，形成循环风险）。
 * <b>跨模块只读聚合走 SQL，不引入编译期依赖。</b>
 */
public interface ReportDailyRepository {

    /**
     * 按门店 + 日期范围查询<b>门店汇总行</b>（barber_id IS NULL）。
     *
     * @param storeIds 允许查看的门店 id（由 application 层按 RBAC 收敛后传入）
     */
    List<ReportDaily> findStoreSummary(List<Long> storeIds, LocalDate from, LocalDate to);

    /** 按门店 + 日期范围查询<b>技师明细行</b>（barber_id IS NOT NULL） */
    List<ReportDaily> findBarberDetail(List<Long> storeIds, LocalDate from, LocalDate to);

    /**
     * 写入或覆盖一行日报（J4 幂等重跑）。
     *
     * <p>实现必须用 {@code INSERT ... ON DUPLICATE KEY UPDATE} 命中
     * {@code uk_store_barber_date}，保证重复执行结果一致。
     *
     * @return 受影响行数（1 = 新增，2 = 覆盖更新）
     */
    int upsert(ReportDaily daily);

    /**
     * 从业务事实表（t_ap_appointment）聚合出指定日期的日报行——预计算的输入。
     *
     * <p>放在仓储层而非领域层：这是一条<b>统计 SQL</b>，不是业务规则。
     * 领域层只负责口径的定义与派生（{@link ReportDaily}），不碰 SQL。
     */
    List<ReportDaily> aggregateFromAppointments(LocalDate bizDate);

    /** 服务品类营收占比的聚合（JOIN 服务项目与分类表） */
    List<ServiceCategoryShare> aggregateCategoryShare(List<Long> storeIds, LocalDate from, LocalDate to);

    /**
     * 全部在营门店 id（管理员全域查询时展开 storeIds）。
     *
     * <p>为什么不用「storeId IS NOT NULL」之类的宽松条件代替：
     * 数据级过滤必须落到<b>确定的 id 集合</b>上，否则「管理员看全域」
     * 会退化成「管理员看所有出现过的数据行」，把已歇业/未开张的门店也算进来。
     */
    List<Long> findAllStoreIds();
}
