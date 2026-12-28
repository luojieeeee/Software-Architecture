package com.jianai.report.domain;

/**
 * 报表统计口径的<b>唯一定义处</b>（FR-19/20/21）。
 *
 * <p>口径一旦散落（SQL 里写死 3、Java 里写死 "COMPLETED"、前端再写死一次），
 * 任何一方改动都会导致「看板数字和明细对不上」。因此这里集中定义，
 * SQL 用 {@code #{}} 引用，领域层派生值也只认这份定义。
 *
 * <p><b>为什么不复用 appointment 模块的 AppointmentStatus 枚举：</b>
 * 那会引入 report → appointment 的编译期依赖（见
 * {@link ReportDailyRepository} 的说明）。报表只在意「哪些状态算营收」，
 * 用状态码常量即可，代价是可控的重复，收益是依赖图保持无环。
 */
public final class ReportCriteria {

    /** 计入营业额与订单量的状态：已完成（顾客到店、服务结束、款项已结） */
    public static final int STATUS_COMPLETED = 3;

    /** 计入爽约数的状态：爽约（已确认但未到店） */
    public static final int STATUS_NO_SHOW = 5;

    /**
     * 明确<b>不计入</b>的状态：PENDING(0) / CONFIRMED(1) / IN_SERVICE(2) / CANCELED(4)。
     * 前三者是「尚未完成的交易」，CANCELED 是「未发生的交易」——都不产生营收。
     */
    public static final int[] EXCLUDED_STATUSES = {0, 1, 2, 4};

    /** 客单价与占比的小数位数 */
    public static final int SCALE = 2;

    private ReportCriteria() {
    }
}
