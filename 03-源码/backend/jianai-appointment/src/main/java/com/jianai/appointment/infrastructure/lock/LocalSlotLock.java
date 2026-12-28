package com.jianai.appointment.infrastructure.lock;

import com.jianai.appointment.domain.SlotLock;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于内存的时段锁实现（本地开发 / 测试用）。
 *
 * <p><b>适用场景：</b>
 * <ul>
 *   <li>本地开发没起 Redis 容器，想先把功能跑通</li>
 *   <li>单元测试不想引入 Redis 依赖</li>
 * </ul>
 *
 * <p><b>局限（必须知晓）：</b>多实例部署下各自为政，完全不互斥。
 * 生产环境由 {@link RedisSlotLock} 承担；本类不注册为 Spring Bean，
 * 仅供无 Spring 的单元测试或本地实验手动实例化，避免同类型 Bean 冲突。
 *
 * <p>用 ConcurrentHashMap 的 {@code putIfAbsent} 保证原子性，
 * 行为与 Redis 版一致（拿不到就返回 false，不阻塞）。
 */
@Slf4j
public class LocalSlotLock implements SlotLock {

    /** key → 过期时间戳（毫秒）。value 存过期时间而非占位符，便于惰性清理 */
    private final Map<String, Long> locks = new ConcurrentHashMap<>();

    @Override
    public boolean tryLock(Long barberId, LocalDate date, LocalTime start, Duration ttl) {
        String key = buildKey(barberId, date, start);
        long now = System.currentTimeMillis();
        long expireAt = now + ttl.toMillis();

        // 惰性清理：顺手清掉已过期的条目，避免 Map 无限增长
        locks.entrySet().removeIf(e -> e.getValue() < now);

        Long previous = locks.putIfAbsent(key, expireAt);
        if (previous == null) {
            return true;
        }
        if (previous < now) {
            // 已过期但还没被清掉 → 用 CAS 抢占（replace 的 3 参形式是原子的）
            if (locks.replace(key, previous, expireAt)) {
                return true;
            }
        }
        log.debug("本地时段锁获取失败 key={}", key);
        return false;
    }

    @Override
    public void unlock(Long barberId, LocalDate date, LocalTime start) {
        locks.remove(buildKey(barberId, date, start));
    }

    /** 当前持有的锁数量（测试断言用） */
    public int heldLockCount() {
        long now = System.currentTimeMillis();
        locks.entrySet().removeIf(e -> e.getValue() < now);
        return locks.size();
    }

    private static String buildKey(Long barberId, LocalDate date, LocalTime start) {
        return "local:" + barberId + ":" + date + ":" + start;
    }
}
