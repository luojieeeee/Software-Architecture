package com.jianai.common.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianai.common.infrastructure.persistence.MqMessagePO;
import com.jianai.common.infrastructure.persistence.MqMessageMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 本地消息表发布器（ADR-005）—— 领域事件的**入库**入口。
 *
 * <p><b>调用时机：</b>必须在业务事务方法内调用（与业务数据同事务）。
 * 消息先落 {@code t_mq_message}（status=PENDING），由
 * {@link MessageRelayJob} 异步扫描并投递到 RabbitMQ。
 *
 * <p><b>为什么不像「事务提交后直接发 MQ」那样简单：</b>
 * 后者存在一个极窄但真实的窗口——事务已提交、消息未发出时进程崩溃，
 * 事件永久丢失。对「到店签到驱动入队」这类**影响业务状态**的事件，
 * 丢失意味着顾客到了店里却拿不到排队号。本地消息表把
 * 「业务 + 消息」收敛为一个本地事务，Relay 补偿投递，彻底消除该窗口。
 *
 * <p><b>幂等：</b>{@code bizKey = routingKey + ":" + 业务单号}，
 * 表上有 {@code uk_biz_key} 唯一索引——同一业务事件重复调用
 * （如接口重试）只会有一条待投递记录。
 */
@Slf4j
@Component
public class MessagePublisher {

    private final MqMessageMapper mqMessageMapper;

    private final ObjectMapper objectMapper;

    public MessagePublisher(MqMessageMapper mqMessageMapper, ObjectMapper objectMapper) {
        this.mqMessageMapper = mqMessageMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 把一条领域事件写入本地消息表（与业务数据同事务）。
     *
     * @param bizKey     业务唯一键（路由键 + 业务单号）
     * @param routingKey RabbitMQ 路由键
     * @param payload    消息体（对象序列化为 JSON；字符串原样存放）
     */
    public void save(String bizKey, String routingKey, Object payload) {
        String json = toJson(payload);
        MqMessagePO po = new MqMessagePO();
        po.setBizKey(bizKey);
        po.setExchange("jianai.topic");
        po.setRoutingKey(routingKey);
        po.setPayload(json);
        po.setStatus(MqMessagePO.STATUS_PENDING);
        po.setRetryCount(0);
        try {
            mqMessageMapper.insert(po);
            log.info("本地消息已入队 bizKey={} rk={}", bizKey, routingKey);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 同一业务事件已存在待投递记录（接口重试/重复调用）——幂等忽略
            log.info("本地消息幂等命中（已存在），跳过 bizKey={}", bizKey);
        }
    }

    private String toJson(Object payload) {
        if (payload instanceof String s) {
            return s;
        }
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            // 事件载荷均为基础类型/字符串，序列化失败属于编程错误，直接抛出
            throw new IllegalStateException("领域事件序列化失败: " + payload, e);
        }
    }
}
