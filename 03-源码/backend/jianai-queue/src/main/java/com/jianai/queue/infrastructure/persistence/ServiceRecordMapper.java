package com.jianai.queue.infrastructure.persistence;

import com.jianai.queue.domain.ServiceRecord;
import com.jianai.queue.domain.ServiceHistoryEntry;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ServiceRecordMapper {
    @Insert("""
            INSERT INTO t_que_service_record(ticket_id, service_id, service_name, original_amount, started_at)
            VALUES(#{ticketId}, #{serviceId}, #{serviceName}, #{originalAmount}, #{startedAt})
            """)
    void insert(ServiceRecord record);

    @Select("SELECT * FROM t_que_service_record WHERE ticket_id=#{ticketId}")
    ServiceRecord findByTicketId(Long ticketId);

    @Update("UPDATE t_que_service_record SET finished_at=#{time} WHERE ticket_id=#{ticketId} AND finished_at IS NULL")
    void finish(@Param("ticketId") Long ticketId, @Param("time") LocalDateTime time);

    @Select("""
            <script>
            SELECT r.*, q.ticket_no, q.appointment_no, s.name AS store_name, b.name AS barber_name,
                   m.member_no, m.phone_masked, a.id AS appointment_id, a.member_id, a.discount_rate,
                   a.review_token, a.pay_amount, a.status AS appointment_status,
                   p.status AS payment_status, p.pay_type, v.score AS review_score, v.content AS review_content
            FROM t_que_service_record r
            JOIN t_que_ticket q ON q.id=r.ticket_id
            LEFT JOIN t_st_store s ON s.id=q.store_id
            LEFT JOIN t_br_barber b ON b.id=q.barber_id
            LEFT JOIN t_mbr_member m ON m.id=q.member_id
            LEFT JOIN t_ap_appointment a ON (a.ticket_id=q.id OR a.appointment_no=q.appointment_no COLLATE utf8mb4_unicode_ci) AND a.deleted=0
            LEFT JOIN t_apt_payment_order p ON p.appointment_id=a.id AND p.deleted=0
            LEFT JOIN t_br_barber_review v ON v.appointment_id=a.id AND v.deleted=0
            WHERE q.deleted=0 AND r.started_at &gt;= #{from} AND r.started_at &lt; #{until}
            <if test='storeId != null'>AND q.store_id=#{storeId}</if>
            <if test='barberId != null'>AND q.barber_id=#{barberId}</if>
            ORDER BY r.started_at DESC, r.id DESC
            </script>
            """)
    List<ServiceHistoryEntry> findByDate(@Param("storeId") Long storeId, @Param("barberId") Long barberId,
            @Param("from") LocalDateTime from, @Param("until") LocalDateTime until);
}
