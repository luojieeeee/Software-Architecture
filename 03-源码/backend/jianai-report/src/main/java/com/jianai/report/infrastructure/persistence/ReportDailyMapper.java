package com.jianai.report.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jianai.report.domain.ServiceCategoryShare;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 日报 Mapper。
 *
 * <p><b>统计口径常量用 {@code ${}} 而非 {@code #{}}：</b>
 * {@code #{}} 会加引号（{@code status = '3'}），与 TINYINT 比较虽能隐式转换，
 * 但会让索引失效的风险上升；更重要的是——这里的值是<b>代码内的编译期常量</b>
 * （{@link com.jianai.report.domain.ReportCriteria}），不是用户输入，
 * 不存在 SQL 注入面。用 {@code ${}} 保持 SQL 字面量语义。
 *
 * <p><b>报表 SQL 的三个性能约定：</b>
 * <ol>
 *   <li>只查预计算表 {@code t_rpt_daily}，不在接口路径上实时聚合业务表</li>
 *   <li>门店维度必带（命中 {@code idx_rpt_store_date}）</li>
 *   <li>营业日聚合由定时任务、交易提交事件及手动刷新触发</li>
 * </ol>
 */
@Mapper
public interface ReportDailyMapper extends BaseMapper<ReportDailyPO> {

    /**
     * 门店汇总行查询（barber_id IS NULL）。
     *
     * @param storeIds 允许查看的门店（RBAC 收敛后传入，不可为空）
     */
    @Select("""
            <script>
            SELECT * FROM t_rpt_daily
             WHERE deleted = 0
               AND barber_id IS NULL
               AND biz_date BETWEEN #{from} AND #{to}
               AND store_id IN
                   <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>
                   #{sid}
                   </foreach>
             ORDER BY biz_date, store_id
            </script>
            """)
    List<ReportDailyPO> selectStoreSummary(@Param("storeIds") List<Long> storeIds,
                                           @Param("from") LocalDate from,
                                           @Param("to") LocalDate to);

    /** 技师明细行查询（barber_id IS NOT NULL） */
    @Select("""
            <script>
            SELECT * FROM t_rpt_daily
             WHERE deleted = 0
               AND barber_id IS NOT NULL
               AND biz_date BETWEEN #{from} AND #{to}
               AND store_id IN
                   <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>
                   #{sid}
                   </foreach>
             ORDER BY biz_date, store_id, barber_id
            </script>
            """)
    List<ReportDailyPO> selectBarberDetail(@Param("storeIds") List<Long> storeIds,
                                           @Param("from") LocalDate from,
                                           @Param("to") LocalDate to);

    /**
     * J4 预计算：从业务事实表直接聚合出「门店汇总行 + 技师明细行」。
     *
     * <p>用 UNION ALL 一次拿两类行，避免两条 SQL 两次扫表。
     * 技师姓名 JOIN 技师表取（排行榜展示需要，避免 N+1）。
     */
    @Select("""
            SELECT NULL            AS id,
                   a.store_id      AS storeId,
                   NULL            AS barberId,
                   a.appointment_date AS bizDate,
                   SUM(CASE WHEN a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_COMPLETED} AND p.status = 2
                            THEN p.amount ELSE 0 END) AS revenue,
                   SUM(CASE WHEN a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_COMPLETED} AND p.status = 2
                            THEN 1 ELSE 0 END)            AS orderCount,
                   0               AS avgPrice,
                   SUM(CASE WHEN a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_NO_SHOW}
                            THEN 1 ELSE 0 END)            AS noShowCount
              FROM t_ap_appointment a
              LEFT JOIN t_apt_payment_order p ON p.appointment_id = a.id AND p.deleted = 0
             WHERE a.deleted = 0 AND a.appointment_date = #{bizDate}
             GROUP BY a.store_id

            UNION ALL

            SELECT NULL            AS id,
                   a.store_id      AS storeId,
                   a.barber_id     AS barberId,
                   a.appointment_date AS bizDate,
                   SUM(CASE WHEN a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_COMPLETED} AND p.status = 2
                            THEN p.amount ELSE 0 END) AS revenue,
                   SUM(CASE WHEN a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_COMPLETED} AND p.status = 2
                            THEN 1 ELSE 0 END)            AS orderCount,
                   0               AS avgPrice,
                   SUM(CASE WHEN a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_NO_SHOW}
                            THEN 1 ELSE 0 END)            AS noShowCount
              FROM t_ap_appointment a
              LEFT JOIN t_apt_payment_order p ON p.appointment_id = a.id AND p.deleted = 0
             WHERE a.deleted = 0 AND a.appointment_date = #{bizDate}
             GROUP BY a.store_id, a.barber_id
            """)
    List<ReportDailyPO> aggregateByStoreAndBarber(@Param("bizDate") LocalDate bizDate);

    /**
     * 写入或覆盖（J4 幂等重跑）。
     *
     * <p><b>为什么不用 MyBatis-Plus 的 saveOrUpdate：</b>它按<b>主键</b>判重，
     * 而这里的业务唯一键是 {@code (store_id, barber_id, biz_date)}——
     * 同一天重跑时 id 是新的，saveOrUpdate 会插成第二行。
     * 必须靠数据库唯一键 {@code uk_rpt_row_key} 兜底（重跑覆盖）。
     */
    @Insert("""
            INSERT INTO t_rpt_daily
                (store_id, barber_id, biz_date, revenue, order_count, avg_price, no_show_count, version, deleted, created_at, updated_at)
            VALUES
                (#{storeId}, #{barberId}, #{bizDate}, #{revenue}, #{orderCount}, #{avgPrice}, #{noShowCount}, 0, 0, NOW(), NOW())
            ON DUPLICATE KEY UPDATE
                revenue       = VALUES(revenue),
                order_count   = VALUES(order_count),
                avg_price     = VALUES(avg_price),
                no_show_count = VALUES(no_show_count),
                version       = version + 1,
                updated_at    = NOW()
            """)
    int upsert(ReportDailyPO po);

    /**
     * 服务品类营收占比（环形图数据源）。
     *
     * <p>只统计已完成单；占比由 {@link ServiceCategoryShare} 按营收计算，
     * SQL 不负责算比率（避免同一口径两处实现）。
     */
    @Select("""
            <script>
            SELECT c.id   AS categoryId,
                   c.name AS categoryName,
                   SUM(p.amount) AS revenue,
                   COUNT(*)          AS orderCount
              FROM t_ap_appointment a
              LEFT JOIN t_apt_payment_order p ON p.appointment_id = a.id AND p.deleted = 0
              JOIN t_sv_service_item s ON s.id = a.service_id
              LEFT JOIN t_sv_category c ON c.id = s.category_id
             WHERE a.deleted = 0
               AND a.status = ${@com.jianai.report.domain.ReportCriteria@STATUS_COMPLETED} AND p.status = 2
               AND a.appointment_date BETWEEN #{from} AND #{to}
               AND a.store_id IN
                   <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>
                   #{sid}
                   </foreach>
             GROUP BY c.id, c.name
             ORDER BY revenue DESC
            </script>
            """)
    List<CategoryShareRow> selectCategoryShare(@Param("storeIds") List<Long> storeIds,
                                               @Param("from") LocalDate from,
                                               @Param("to") LocalDate to);

    /** 全部在营门店 id */
    @Select("SELECT id FROM t_st_store WHERE deleted = 0 AND status = 1 ORDER BY id")
    List<Long> selectAllStoreIds();

    /** 品类占比查询的中间行（非 PO，仅承载聚合结果） */
    class CategoryShareRow {
        private Long categoryId;
        private String categoryName;
        private java.math.BigDecimal revenue;
        private Integer orderCount;

        public Long getCategoryId() {
            return categoryId;
        }

        public String getCategoryName() {
            return categoryName;
        }

        public java.math.BigDecimal getRevenue() {
            return revenue;
        }

        public Integer getOrderCount() {
            return orderCount;
        }
    }
}
