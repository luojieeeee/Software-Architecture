package com.jianai.common.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 本地消息表 PO（ADR-005 可靠投递）。
 *
 * <p>与业务数据同库同事务写入：事务提交则消息必然存在（待投递），
 * 事务回滚则消息不存在——从根上消除「业务成功但事件丢失」窗口。
 * 实际投递由 {@code MessageRelayJob}（J3，每 5s）完成。
 *
 * <p>放在 {@code common.infrastructure.persistence} 包下是为了命中启动类的
 * {@code @MapperScan("com.jianai.*.infrastructure.persistence")} 扫描规则。
 */
@Data
@TableName("t_mq_message")
public class MqMessagePO {

    /** 待投递 */
    public static final String STATUS_PENDING = "PENDING";

    /** 已投递（终态） */
    public static final String STATUS_SENT = "SENT";

    /** 重试耗尽（终态，需人工介入） */
    public static final String STATUS_FAILED = "FAILED";

    /** 最大重试次数，超过转 FAILED */
    public static final int MAX_RETRY = 5;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务唯一键：路由键 + 业务单号，同键重复插入被唯一索引拦截（投递幂等） */
    private String bizKey;

    private String exchange;

    private String routingKey;

    /** 消息体 JSON */
    private String payload;

    private String status;

    private Integer retryCount;

    private LocalDateTime nextRetryAt;

    private String errorMsg;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
