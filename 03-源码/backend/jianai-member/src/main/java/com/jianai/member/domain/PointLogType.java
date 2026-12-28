package com.jianai.member.domain;

/**
 * 积分流水类型（t_mbr_point_log.biz_type）。
 */
public enum PointLogType {

    /** 消费赠送（1 元 = 1 分） */
    EARN(1, "消费赠送"),

    /** 积分扣减（兑换 / 冲正） */
    DEDUCT(2, "积分扣减");

    private final int code;

    private final String label;

    PointLogType(int code, String label) {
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
    public static PointLogType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (PointLogType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        return null;
    }
}
