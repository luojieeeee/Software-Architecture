package com.jianai.appointment.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 预约时段锁端口（领域层定义的抽象，六边形架构的「端口」）。
 *
 * <p><b>为什么接口放在 domain 而不是 infrastructure：</b>
 * 最初放在 infrastructure，结果 application 层注入它时违反 R1
 * （application 不得依赖 infrastructure），被 CI 门禁拦下。
 * 按依赖倒置修正：<b>由领域层声明「我需要什么能力」</b>，
 * 基础设施层负责实现。
 *
 * <p>接口只涉及 JDK 类型，不含任何 Redis/Spring 细节，
 * 因此不违反 R2（domain 禁框架）。
 *
 * <p>实现：
 * <ul>
 *   <li>{@code infrastructure.lock.RedisSlotLock} —— 生产环境</li>
 *   <li>{@code infrastructure.lock.LocalSlotLock} —— 本地开发/测试</li>
 * </ul>
 */
public interface SlotLock {

    /**
     * 尝试获取时段锁。
     *
     * @param barberId 技师 ID
     * @param date     预约日期
     * @param start    开始时刻
     * @param ttl      锁自动过期时间
     * @return true 表示获取成功；false 表示时段正被他人占用
     */
    boolean tryLock(Long barberId, LocalDate date, LocalTime start, Duration ttl);

    /**
     * 释放时段锁。
     *
     * <p>只在确认业务失败时调用。业务成功时不主动释放，
     * 让 TTL 自然过期 —— 此时段已被真实预约占用，锁继续保留
     * 反而能防住「取消后立刻重约同一时段」的抖动。
     */
    void unlock(Long barberId, LocalDate date, LocalTime start);
}
