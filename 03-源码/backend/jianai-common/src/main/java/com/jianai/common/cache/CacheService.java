package com.jianai.common.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * 缓存服务 —— Cache-Aside + 三防（ADR-007，对应 06-运行架构视图 §6.3-R2）。
 *
 * <p><b>三防的落点（答辩可逐条指认）：</b>
 * <pre>
 *   防穿透：查不到的结果也写缓存 —— 空值哨兵 {@link #NULL_SENTINEL}，TTL 60s
 *   防击穿：回源前先抢重建锁 lock:rebuild:{key}，未抢到的线程短暂等待后重读
 *   防雪崩：TTL 加随机抖动（base + 0~jitter），打散过期时刻
 * </pre>
 *
 * <p><b>降级策略（为什么缓存挂了不能拖垮业务）：</b>
 * Redis 抛异常时<b>直接回源 DB</b>并记日志，绝不把异常抛给调用方。
 * 缓存是加速器不是依赖——这条与 06-运行架构视图 §6.8.1
 * 「Redis 不可用 → 功能正常，稍慢」一致。
 *
 * <p><b>开关：</b>{@code jianai.cache.enabled=false} 时全量回源，
 * 用于排查「缓存与 DB 不一致」类问题（§6.8.2）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CacheService {

    /** 空值哨兵：表示「查过，确实没有」，与「没查过（key 不存在）」区分开 */
    public static final String NULL_SENTINEL = "__NULL__";

    /** 空值哨兵 TTL（短一些，避免真实数据写入后长时间读到空） */
    private static final Duration NULL_TTL = Duration.ofSeconds(60);

    /** 重建锁 TTL：只需覆盖一次回源耗时，不宜过长（否则回源失败时阻塞更久） */
    private static final Duration REBUILD_LOCK_TTL = Duration.ofSeconds(3);

    /** 未抢到重建锁时的重试次数与间隔 */
    private static final int REBUILD_WAIT_TIMES = 5;
    private static final long REBUILD_WAIT_MS = 50L;

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${jianai.cache.enabled:true}")
    private boolean enabled;

    @Value("${jianai.cache.ttl-seconds:600}")
    private long ttlSeconds;

    @Value("${jianai.cache.jitter-seconds:60}")
    private long jitterSeconds;

    private final AtomicLong hitCount = new AtomicLong();
    private final AtomicLong missCount = new AtomicLong();

    /**
     * 读缓存，未命中则回源并回填。
     *
     * @param key      缓存键（建议带业务维度，如 {@code jianai:report:dash:1:2026-10}）
     * @param type     反序列化目标类型
     * @param loader   回源函数（查 DB）
     * @return 结果，可能为 {@code null}（表示确实无数据）
     */
    public <T> T getOrLoad(String key, Class<T> type, Supplier<T> loader) {
        if (!enabled) {
            return loader.get();
        }
        try {
            String cached = stringRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                if (NULL_SENTINEL.equals(cached)) {
                    hitCount.incrementAndGet();
                    log.debug("缓存命中空值哨兵 key={}", key);
                    return null;
                }
                T value = deserialize(cached, type);
                if (value != null) {
                    hitCount.incrementAndGet();
                    return value;
                }
                // 反序列化失败（发版改了 DTO 结构等）：按未命中处理，回源后覆盖旧值
                log.warn("缓存值不可用，按未命中回源 key={}", key);
            }
        } catch (Exception e) {
            // 缓存读失败不致命：降级为直接回源
            log.warn("缓存读取异常，回源 DB key={}", key, e);
            return loader.get();
        }

        missCount.incrementAndGet();
        return rebuild(key, type, loader);
    }

    /** 回源 + 回填（含重建锁与空值哨兵） */
    private <T> T rebuild(String key, Class<T> type, Supplier<T> loader) {
        String lockKey = "lock:rebuild:" + key;
        boolean locked = tryLock(lockKey);
        if (!locked) {
            // 防击穿：已有线程在回源，等它写完再读（而不是自己也去打 DB）
            return waitAndReread(key, type, loader);
        }
        try {
            T value = loader.get();
            if (value == null) {
                setRaw(key, NULL_SENTINEL, NULL_TTL);
                return null;
            }
            setRaw(key, serialize(value), ttlWithJitter());
            return value;
        } finally {
            releaseLock(lockKey);
        }
    }

    /** 删除（写操作后主动失效） */
    public void evict(String key) {
        if (!enabled) {
            return;
        }
        try {
            stringRedisTemplate.delete(key);
            log.debug("缓存已失效 key={}", key);
        } catch (Exception e) {
            log.warn("缓存失效失败（可容忍，最多读到 TTL 内的旧值）key={}", key, e);
        }
    }

    /** 按前缀批量失效（日报重算后失效某门店的全部看板缓存） */
    public void evictByPrefix(String prefix) {
        if (!enabled) {
            return;
        }
        try {
            var keys = stringRedisTemplate.keys(prefix + "*");
            if (keys != null && !keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
                log.info("缓存按前缀失效 prefix={} count={}", prefix, keys.size());
            }
        } catch (Exception e) {
            log.warn("按前缀失效缓存失败 prefix={}", prefix, e);
        }
    }

    /** 缓存命中率（对应 §6.9 观测指标 cache.hit.rate） */
    public double hitRate() {
        long total = hitCount.get() + missCount.get();
        return total == 0 ? 0.0 : hitCount.get() * 1.0 / total;
    }

    // ==================== 私有 ====================

    private <T> T waitAndReread(String key, Class<T> type, Supplier<T> loader) {
        for (int i = 0; i < REBUILD_WAIT_TIMES; i++) {
            sleepQuietly(REBUILD_WAIT_MS);
            try {
                String cached = stringRedisTemplate.opsForValue().get(key);
                if (cached != null) {
                    return NULL_SENTINEL.equals(cached) ? null : deserialize(cached, type);
                }
            } catch (Exception e) {
                log.debug("等待重读缓存失败 key={}", key, e);
            }
        }
        // 等不到（回源线程异常/极慢）：自己回源，不能让请求空手而归
        log.warn("等待缓存重建超时，直接回源 key={}", key);
        return loader.get();
    }

    private boolean tryLock(String lockKey) {
        try {
            Boolean ok = stringRedisTemplate.opsForValue()
                    .setIfAbsent(lockKey, "1", REBUILD_LOCK_TTL);
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.warn("重建锁获取失败，按未抢到处理 key={}", lockKey, e);
            return false;
        }
    }

    private void releaseLock(String lockKey) {
        try {
            stringRedisTemplate.delete(lockKey);
        } catch (Exception e) {
            log.warn("重建锁释放失败（靠 TTL 兜底）key={}", lockKey, e);
        }
    }

    private void setRaw(String key, String value, Duration ttl) {
        try {
            stringRedisTemplate.opsForValue().set(key, value, ttl);
        } catch (Exception e) {
            log.warn("缓存写入失败（下次请求重新回源）key={}", key, e);
        }
    }

    /** 防雪崩：TTL 加随机抖动 */
    private Duration ttlWithJitter() {
        long jitter = jitterSeconds <= 0 ? 0 : ThreadLocalRandom.current().nextLong(jitterSeconds + 1);
        return Duration.ofSeconds(ttlSeconds + jitter);
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("缓存序列化失败", e);
        }
    }

    private <T> T deserialize(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            // 缓存里的值反序列化不了（如发版改了 DTO 结构）：当作未命中，回源覆盖
            log.warn("缓存反序列化失败，按未命中处理 type={}", type.getSimpleName(), e);
            return null;
        }
    }

    private void sleepQuietly(long ms) {
        try {
            TimeUnit.MILLISECONDS.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
