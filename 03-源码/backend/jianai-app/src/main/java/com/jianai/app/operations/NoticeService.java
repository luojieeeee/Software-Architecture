package com.jianai.app.operations;

import com.jianai.common.event.MemberNotice;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NoticeService {
    private final JdbcTemplate jdbc;

    @EventListener
    public void publish(MemberNotice notice) {
        if (notice.memberId() == null) return;
        jdbc.update("""
                INSERT INTO t_ops_notice(member_id,event_key,title,body,target) VALUES (?,?,?,?,?)
                ON DUPLICATE KEY UPDATE event_key=t_ops_notice.event_key
                """, notice.memberId(), notice.key(), notice.title(), notice.body(), notice.target());
    }

    @Scheduled(fixedDelay = 60000)
    public void sendArrivalReminders() {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
                INSERT INTO t_ops_notice(member_id,event_key,title,body,target)
                SELECT a.member_id,CONCAT('arrival:',a.id,':',a.appointment_date,':',a.start_time),
                       '预约即将开始',CONCAT(a.appointment_no,' 将于 ',a.appointment_date,' ',a.start_time,' 开始，请安排到店'),
                       'orders'
                FROM t_ap_appointment a
                WHERE a.deleted=0 AND a.order_source=0 AND a.status=1 AND a.member_id IS NOT NULL
                  AND TIMESTAMP(a.appointment_date,a.start_time) BETWEEN ? AND ?
                  AND NOT EXISTS (SELECT 1 FROM t_que_ticket q WHERE q.deleted=0
                      AND q.appointment_no COLLATE utf8mb4_unicode_ci=a.appointment_no COLLATE utf8mb4_unicode_ci)
                  AND NOT EXISTS (SELECT 1 FROM t_ops_closure c WHERE c.revoked_at IS NULL AND c.store_id=a.store_id
                      AND (c.barber_id IS NULL OR c.barber_id=a.barber_id)
                      AND c.starts_at < TIMESTAMP(a.appointment_date,a.start_time)
                          + INTERVAL MOD(TIME_TO_SEC(TIMEDIFF(a.end_time,a.start_time))+86400,86400) SECOND
                      AND c.ends_at > TIMESTAMP(a.appointment_date,a.start_time))
                ON DUPLICATE KEY UPDATE event_key=t_ops_notice.event_key
                """, now, now.plusMinutes(60));
    }

    public Inbox list(long memberId, long before) {
        var messages = jdbc.query("""
                SELECT id,title,body,target,created_at,read_at FROM t_ops_notice
                WHERE member_id=? AND id<? ORDER BY id DESC LIMIT 30
                """, (r,n) -> new Notice(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),
                r.getObject(5,LocalDateTime.class), r.getObject(6,LocalDateTime.class)), memberId,before);
        return new Inbox(messages, unread(memberId));
    }

    public int unread(long memberId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM t_ops_notice WHERE member_id=? AND read_at IS NULL",
                Integer.class, memberId);
    }

    public void read(long memberId, long id) {
        jdbc.update("UPDATE t_ops_notice SET read_at=NOW(6) WHERE member_id=? AND id=? AND read_at IS NULL",
                memberId,id);
    }

    public record Notice(long id,String title,String body,String target,LocalDateTime createdAt,LocalDateTime readAt) {}
    public record Inbox(List<Notice> messages,int unread) {}
}
