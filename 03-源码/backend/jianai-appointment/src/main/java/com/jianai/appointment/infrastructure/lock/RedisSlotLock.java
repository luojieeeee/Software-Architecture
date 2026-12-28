package com.jianai.appointment.infrastructure.lock;

import com.jianai.appointment.domain.SlotLock;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 基于 Redis 的时段锁实现（三层防超卖的第一层）。
 *
 * <p><b>实现要点：</b>
 * <ul>
 *   <li>用 {@code SET key value NX PX ttl} 保证原子性。
 *       拆成「先 EXISTS 判断再 SET」是经典错误 —— 两步之间存在竞态窗口。</li>
 *   <li>TTL 兜底：即使持有锁的线程崩溃，锁也会自动释放，
 *       不会让该时段永久不可约。</li>
 *   <li>value 存一个随机/线程标识，理论上可用于「只删自己的锁」。
 *       本实现刻意简化为直接 delete，因为业务上失败即整笔失败，
 *       不存在「误删他人锁」的场景（key 已包含 barber+date+start，粒度足够细）。</li>
 * </ul>
 *
 * <p><b>为什么这不是绝对可靠：</b>Redis 主从切换时锁可能丢失（异步复制），
 * 所以必须配合数据库唯一索引。三层防护各自的失效模式不重叠，
 * 叠起来才是可靠的 —— 见 04-数据架构视图.md §4.6.2。
 */
@Slf4j
@Component
public class RedisSlotLock implements SlotLock {

    /** 锁 key 前缀。时段粒度 = 技师 + 日期 + 开始时刻 */
    private static final String KEY_PREFIX = "lock:appointment:slot:";

    private final StringRedisTemplate redisTemplate;

    public RedisSlotLock(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryLock(Long barberId, LocalDate date, LocalTime start, Duration ttl) {
        String key = buildKey(barberId, date, start);
        try {
            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", ttl);
            boolean ok = Boolean.TRUE.equals(acquired);
            if (!ok) {
                log.debug("时段锁获取失败 key={}（他人正在预约同一时段）", key);
            }
            return ok;
        } catch (Exception e) {
            // Redis 故障时**放行**而非拒绝：锁是优化手段，不是正确性保证。
            // 真正保证不超卖的是数据库唯一索引。若此处拒绝请求，
            // Redis 一挂整个预约功能就不可用，得不偿失。
            log.error("Redis 时段锁异常，降级为放行 key={}", key, e);
            return true;
        }
    }

    @Override
    public void unlock(Long barberId, LocalDate date, LocalTime start) {
        try {
            redisTemplate.delete(buildKey(barberId, date, start));
        } catch (Exception e) {
            // 释放失败不影响业务（TTL 会兜底），仅记录
            log.warn("释放时段锁失败 key={}", buildKey(barberId, date, start), e);
        }
    }

    private static String buildKey(Long barberId, LocalDate date, LocalTime start) {
        return KEY_PREFIX + barberId + ":" + date + ":" + start;
    }
}
