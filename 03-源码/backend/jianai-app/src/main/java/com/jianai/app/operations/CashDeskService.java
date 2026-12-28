package com.jianai.app.operations;

import com.jianai.common.event.TenderRecorded;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CashDeskService {
    private final JdbcTemplate jdbc;

    public record Entry(String paymentNo,int payType,int action,BigDecimal amount,Long handledBy,LocalDateTime occurredAt) {}
    public record Summary(int payType,BigDecimal received,BigDecimal refunded) {}
    public record Preview(LocalDateTime startsAt,LocalDateTime endsAt,List<Summary> channels,BigDecimal cashNet) {}
    public record CloseRequest(@NotNull LocalDateTime startsAt,@NotNull LocalDateTime endsAt,
            @NotNull @DecimalMin("0") @Digits(integer=10,fraction=2) BigDecimal openingCash,
            @NotNull @DecimalMin("0") @Digits(integer=10,fraction=2) BigDecimal countedCash,
            @NotNull @Digits(integer=10,fraction=2) BigDecimal observedCashNet,
            @Size(max=250) String note) {}
    public record Close(long id,LocalDateTime startsAt,LocalDateTime endsAt,BigDecimal openingCash,
                        BigDecimal countedCash,BigDecimal expectedCash,String note,long closedBy) {
        public BigDecimal getDifference() { return countedCash.subtract(expectedCash); }
    }

    @EventListener
    public void record(TenderRecorded event) {
        lockDesk(event.storeId());
        jdbc.update("""
                INSERT INTO t_ops_tender(store_id,payment_no,pay_type,action_type,amount,handled_by)
                VALUES (?,?,?,?,?,?)
                """,event.storeId(),event.paymentNo(),event.payType(),event.action(),event.amount(),event.handledBy());
    }

    public Preview preview(long storeId,LocalDateTime start,LocalDateTime end) {
        validateWindow(start,end);
        var totals = jdbc.query("""
                SELECT pay_type,SUM(IF(action_type=1,amount,0)),SUM(IF(action_type=2,amount,0))
                FROM t_ops_tender WHERE store_id=? AND occurred_at>=? AND occurred_at<? GROUP BY pay_type ORDER BY pay_type
                """,(r,n)->new Summary(r.getInt(1),r.getBigDecimal(2),r.getBigDecimal(3)),storeId,start,end);
        var net = totals.stream().filter(t->t.payType()==3).map(t->t.received().subtract(t.refunded()))
                .findFirst().orElse(BigDecimal.ZERO);
        return new Preview(start,end,totals,net);
    }

    public List<Close> history(long storeId) {
        return jdbc.query("""
                SELECT id,starts_at,ends_at,opening_cash,counted_cash,expected_cash,note,closed_by
                FROM t_ops_shift_close WHERE store_id=? ORDER BY ends_at DESC LIMIT 100
                """,(r,n)->new Close(r.getLong(1),r.getObject(2,LocalDateTime.class),r.getObject(3,LocalDateTime.class),
                r.getBigDecimal(4),r.getBigDecimal(5),r.getBigDecimal(6),r.getString(7),r.getLong(8)),storeId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Close close(long storeId,CloseRequest request,long actor) {
        lockDesk(storeId);
        var previous=history(storeId);
        if (!previous.isEmpty() && !previous.get(0).endsAt().equals(request.startsAt()))
            throw new BizException(ErrorCode.CONFLICT,"本班起点须与上一班交接时间一致，请刷新");
        var snapshot=preview(storeId,request.startsAt(),request.endsAt());
        if (snapshot.cashNet().compareTo(request.observedCashNet())!=0)
            throw new BizException(ErrorCode.CONFLICT,"现金流水已更新，请重新核对后交班");
        var expected=request.openingCash().add(snapshot.cashNet());
        if (expected.compareTo(request.countedCash())!=0 && (request.note()==null || request.note().isBlank()))
            throw new BizException(ErrorCode.BAD_REQUEST,"请填写现金差额说明");
        jdbc.update("""
                INSERT INTO t_ops_shift_close(store_id,starts_at,ends_at,opening_cash,counted_cash,expected_cash,note,closed_by)
                VALUES (?,?,?,?,?,?,?,?)
                """,storeId,request.startsAt(),request.endsAt(),request.openingCash(),request.countedCash(),expected,request.note(),actor);
        return history(storeId).get(0);
    }

    public List<Entry> entries(long storeId,LocalDateTime start,LocalDateTime end) {
        validateWindow(start,end);
        return jdbc.query("""
                SELECT payment_no,pay_type,action_type,amount,handled_by,occurred_at FROM t_ops_tender
                WHERE store_id=? AND occurred_at>=? AND occurred_at<? ORDER BY occurred_at,id
                """,(r,n)->new Entry(r.getString(1),r.getInt(2),r.getInt(3),r.getBigDecimal(4),r.getObject(5,Long.class),
                r.getObject(6,LocalDateTime.class)),storeId,start,end);
    }

    private void lockDesk(long storeId) {
        jdbc.update("INSERT INTO t_ops_cash_desk(store_id) VALUES (?) ON DUPLICATE KEY UPDATE store_id=t_ops_cash_desk.store_id",storeId);
    }

    private void validateWindow(LocalDateTime start,LocalDateTime end) {
        if (!start.isBefore(end) || end.isAfter(LocalDateTime.now().truncatedTo(ChronoUnit.MICROS))
                || end.isAfter(start.plusDays(2)))
            throw new BizException(ErrorCode.BAD_REQUEST,"交班区间须为已结束、最长 48 小时的时段");
    }
}
