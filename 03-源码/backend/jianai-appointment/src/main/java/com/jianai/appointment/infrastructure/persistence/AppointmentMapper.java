package com.jianai.appointment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

/**
 * 预约 Mapper。
 *
 * <p>分页查询用 {@link BaseMapper#selectPage}（MyBatis-Plus 自带分页插件），
 * 无需手写 LIMIT SQL，也就不会有 SQL 注入风险。
 */
@Mapper
public interface AppointmentMapper extends BaseMapper<AppointmentPO> {
    @Select("""
            SELECT EXISTS(SELECT 1 FROM t_ops_closure
            WHERE revoked_at IS NULL AND store_id=#{storeId}
              AND (barber_id IS NULL OR barber_id=#{barberId})
              AND starts_at < #{end} AND ends_at > #{start})
            """)
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    boolean hasClosure(Long storeId, Long barberId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    @Select("SELECT id FROM t_mbr_member WHERE id=#{id} AND deleted=0 FOR UPDATE")
    @Options(flushCache = Options.FlushCachePolicy.TRUE, useCache = false)
    Long lockMember(Long id);

    @Select("SELECT COUNT(*) > 0 FROM t_que_ticket WHERE appointment_no=#{number} AND deleted=0 AND status IN (1,2,3)")
    boolean hasActiveCheckin(String number);

    @Select("""
            <script>
            SELECT a.id AS appointment_id, p.status AS payment_status, p.pay_type,
                   CASE WHEN p.status=2 THEN p.amount ELSE 0 END AS paid_amount,
                   (r.id IS NOT NULL) AS reviewed
            FROM t_ap_appointment a
            LEFT JOIN t_apt_payment_order p ON p.appointment_id=a.id AND p.deleted=0
            LEFT JOIN t_br_barber_review r ON r.appointment_id=a.id AND r.deleted=0
            WHERE a.deleted=0 AND a.id IN
            <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>
            </script>
            """)
    java.util.List<com.jianai.appointment.domain.AppointmentSummary> findSummaries(
            @org.apache.ibatis.annotations.Param("ids") java.util.List<Long> ids);

    @Select("SELECT * FROM t_ap_appointment WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    // 等待行锁后，后续支付和预约查询须读取当前已提交状态。
    @Options(flushCache = Options.FlushCachePolicy.TRUE, useCache = false)
    AppointmentPO selectByIdForUpdate(Long id);
}
