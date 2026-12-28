package com.jianai.appointment.application;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 预约单号生成器。
 *
 * <p>格式：{@code AP + yyyyMMddHHmmss + 4位随机数}，如
 * {@code AP20261024143007}。
 *
 * <p><b>为什么不用数据库自增 ID 作为对外单号：</b>
 * <ul>
 *   <li>自增 ID 暴露业务规模（竞争对手能看出你一天多少单）</li>
 *   <li>自增 ID 在分库分表时难以保证唯一</li>
 *   <li>单号带时间前缀，客服凭单号就能大致判断时间，排查方便</li>
 * </ul>
 *
 * <p><b>为什么用随机数而非自增序列：</b>时间戳精确到秒，同一秒内的
 * 多笔预约靠 4 位随机数区分。10000 个 slot 对单门店单秒并发足够；
 * 数据库上仍有 {@code appointment_no} 唯一索引兜底，极端碰撞时
 * 插入失败可重试。
 */
@Component
public class AppointmentNoGenerator {

    private static final String PREFIX = "AP";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 生成预约单号 */
    public String generate() {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        int random = ThreadLocalRandom.current().nextInt(10000);
        return PREFIX + timestamp + String.format("%04d", random);
    }
}
