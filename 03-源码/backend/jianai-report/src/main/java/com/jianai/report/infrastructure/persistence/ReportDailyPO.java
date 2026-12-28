package com.jianai.report.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 日报预计算行 PO。
 *
 * <p><b>为什么没有 {@code rowKey} 字段：</b>它是 MySQL 的
 * <b>STORED 生成列</b>，由数据库根据 store_id / barber_id / biz_date
 * 自动算出（见 V12 DDL）。若在这里也声明，MyBatis-Plus 会把它写进
 * INSERT 语句，MySQL 直接报「生成列不可赋值」。
 *
 * <p><b>唯一键为什么是生成列而非复合索引：</b>MySQL 唯一索引允许多个 NULL，
 * 门店汇总行（barber_id IS NULL）会被重复插入——J4 每日重跑会攒出一堆
 * 重复汇总行。生成列把 NULL 编码成 'S'，汇总行也有非空唯一键，
 * 重跑即覆盖。与 V10 预约防超卖索引是同一类问题的同一种解法。
 */
@Data
@TableName("t_rpt_daily")
public class ReportDailyPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long storeId;

    /** NULL = 门店汇总行 */
    private Long barberId;

    private LocalDate bizDate;

    private BigDecimal revenue;

    private Integer orderCount;

    private BigDecimal avgPrice;

    private Integer noShowCount;

    @Version
    private Integer version;

    @TableField("deleted")
    private Integer deleted;
}
