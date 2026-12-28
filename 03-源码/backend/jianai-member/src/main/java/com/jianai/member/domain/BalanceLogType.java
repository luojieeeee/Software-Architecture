package com.jianai.member.domain;

/**
 * 储值流水类型（t_mbr_balance_log.biz_type）。
 *
 * <p><b>为什么赠款单独一类（GIFT）而不并入 RECHARGE：</b>充值赠送是
 * 「营销成本」，与实付本金是两笔钱。合并后无法核算赠送力度
 * （赠送/实付比），也对账不清。营销活动效果分析依赖这个拆分。
 */
public enum BalanceLogType {

    /** 充值（实付本金） */
    RECHARGE(1, "充值"),

    /** 充值赠送（档位赠送，服务端计算） */
    GIFT(2, "充值赠送"),

    /** 消费扣减（预约支付等） */
    CONSUME(3, "消费"),

    /** 退费（取消/爽约退回） */
    REFUND(4, "退费");

    private final int code;

    private final String label;

    BalanceLogType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 数据库码值 → 枚举；未知值返回 null（调用方需决定兜底策略） */
    public static BalanceLogType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (BalanceLogType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        return null;
    }
}
