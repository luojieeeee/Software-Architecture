package com.jianai.app.operations;

import com.jianai.barber.domain.BarberRepository;
import com.jianai.common.event.MemberNotice;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ClosureService {
    private final JdbcTemplate jdbc;
    private final BarberRepository barbers;
    private final NoticeService notices;

    public record Request(@NotNull @Positive Long storeId, @Positive Long barberId,
                          @NotNull LocalDateTime startsAt,@NotNull LocalDateTime endsAt,
                          @NotBlank @Size(max=160) String reason) {}
    public record Impact(long id,String number,long memberId,String barber,String service,
                         LocalDateTime startsAt,int status,boolean checkedIn) {}
    public record Closure(long id,long storeId,Long barberId,LocalDateTime startsAt,LocalDateTime endsAt,
                          String reason,LocalDateTime revokedAt) {}
    public record Applied(long id,List<Impact> impacted) {}

    public List<Closure> list(long storeId) {
        return jdbc.query("""
                SELECT id,store_id,barber_id,starts_at,ends_at,reason,revoked_at FROM t_ops_closure
                WHERE store_id=? ORDER BY starts_at DESC,id DESC LIMIT 100
                """,(r,n)->new Closure(r.getLong(1),r.getLong(2),r.getObject(3,Long.class),
                r.getObject(4,LocalDateTime.class),r.getObject(5,LocalDateTime.class),r.getString(6),
                r.getObject(7,LocalDateTime.class)),storeId);
    }

    public List<Impact> preview(Request request) {
        validate(request);
        barberIds(request.storeId(),request.barberId());
        return impact(request.storeId(),request.barberId(),request.startsAt(),request.endsAt());
    }

    public List<Impact> remaining(long storeId,long id) {
        var c = listOne(storeId,id);
        if (c.revokedAt()!=null || !c.endsAt().isAfter(LocalDateTime.now())) return List.of();
        return impact(storeId,c.barberId(),c.startsAt(),c.endsAt());
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Applied apply(Request request,long actor) {
        validate(request);
        lockBarbers(request.storeId(), request.barberId());
        var impacted = impact(request.storeId(),request.barberId(),request.startsAt(),request.endsAt());
        var key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var stmt=connection.prepareStatement("""
                    INSERT INTO t_ops_closure(store_id,barber_id,starts_at,ends_at,reason,created_by)
                    VALUES (?,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS);
            stmt.setLong(1,request.storeId());
            stmt.setObject(2,request.barberId());
            stmt.setObject(3,request.startsAt());
            stmt.setObject(4,request.endsAt());
            stmt.setString(5,request.reason().strip());
            stmt.setLong(6,actor);
            return stmt;
        }, key);
        long id = key.getKey().longValue();
        for (Impact order : impacted) {
            notices.publish(MemberNotice.order(order.memberId(),"closure:"+id+":"+order.id(),
                    "预约受门店安排变更影响",order.number()+" 受到停业或请假影响，原因："+request.reason().strip()+"。请自助改约或联系门店。"));
        }
        return new Applied(id,impacted);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void revoke(long storeId,long id) {
        var closure = listOne(storeId,id);
        lockBarbers(storeId,closure.barberId());
        if (jdbc.update("UPDATE t_ops_closure SET revoked_at=NOW(6) WHERE id=? AND store_id=? AND revoked_at IS NULL",id,storeId)==0) return;
        if (!closure.endsAt().isAfter(LocalDateTime.now())) return;
        for (Impact order : impact(storeId,closure.barberId(),closure.startsAt(),closure.endsAt())) {
            notices.publish(MemberNotice.order(order.memberId(),"closure-revoked:"+id+":"+order.id(),
                    "门店安排已更新",order.number()+" 对应的临时停业或请假已撤销，请在订单页核对当前安排。"));
        }
    }

    private Closure listOne(long storeId,long id) {
        return jdbc.query("""
                SELECT id,store_id,barber_id,starts_at,ends_at,reason,revoked_at FROM t_ops_closure WHERE store_id=? AND id=?
                """,(r,n)->new Closure(r.getLong(1),r.getLong(2),r.getObject(3,Long.class),r.getObject(4,LocalDateTime.class),
                r.getObject(5,LocalDateTime.class),r.getString(6),r.getObject(7,LocalDateTime.class)),storeId,id)
                .stream().findFirst().orElseThrow(()->new BizException(ErrorCode.NOT_FOUND,"临时安排不存在"));
    }

    private List<Impact> impact(long storeId,Long barberId,LocalDateTime start,LocalDateTime end) {
        return jdbc.query("""
                SELECT a.id,a.appointment_no,a.member_id,a.barber_name,a.service_name,
                       TIMESTAMP(a.appointment_date,a.start_time),a.status,
                       EXISTS(SELECT 1 FROM t_que_ticket q WHERE q.deleted=0
                            AND q.appointment_no COLLATE utf8mb4_unicode_ci=a.appointment_no COLLATE utf8mb4_unicode_ci
                            AND q.status IN (1,2,3))
                FROM t_ap_appointment a
                WHERE a.deleted=0 AND a.order_source=0 AND a.status IN (0,1)
                  AND a.store_id=? AND (? IS NULL OR a.barber_id=?)
                  AND TIMESTAMP(a.appointment_date,a.start_time)<?
                  AND TIMESTAMP(a.appointment_date,a.start_time)
                      + INTERVAL MOD(TIME_TO_SEC(TIMEDIFF(a.end_time,a.start_time))+86400,86400) SECOND > ?
                ORDER BY a.appointment_date,a.start_time,a.id
                """,(r,n)->new Impact(r.getLong(1),r.getString(2),r.getLong(3),r.getString(4),r.getString(5),
                r.getObject(6,LocalDateTime.class),r.getInt(7),r.getBoolean(8)),storeId,barberId,barberId,end,start);
    }

    private List<Long> barberIds(long storeId,Long barberId) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM t_st_store WHERE id=? AND deleted=0",Integer.class,storeId)==0)
            throw new BizException(ErrorCode.STORE_NOT_FOUND);
        var ids = jdbc.queryForList("SELECT id FROM t_br_barber WHERE store_id=? AND deleted=0 ORDER BY id",Long.class,storeId);
        if (barberId==null) return ids;
        if (!ids.contains(barberId)) throw new BizException(ErrorCode.BARBER_NOT_FOUND);
        return List.of(barberId);
    }

    private void lockBarbers(long storeId,Long barberId) {
        for (Long id : barberIds(storeId,barberId)) {
            barbers.findByIdForUpdate(id).orElseThrow(()->new BizException(ErrorCode.BARBER_NOT_FOUND));
        }
    }

    private void validate(Request request) {
        if (!request.startsAt().isBefore(request.endsAt())
                || !request.endsAt().isAfter(LocalDateTime.now())
                || request.endsAt().isAfter(request.startsAt().plusDays(90)))
            throw new BizException(ErrorCode.BAD_REQUEST,"请选择有效且不超过 90 天的停业或请假时段");
    }
}
