package com.jianai.appointment.domain;

import java.time.LocalDateTime;

/**
 * 领域事件标记接口。
 *
 * <p><b>为什么不用 Spring 的 ApplicationEvent：</b>
 * 那需要 domain 层依赖 spring-context，违反 R2（domain 禁框架）。
 * 领域对象只负责**记录**发生过什么，由 application 层在事务提交后
 * 统一发布 —— 这也是保证「事务成功才发消息」的关键。
 */
public interface DomainEvent {

    /** 事件发生时间 */
    LocalDateTime occurredAt();
}
