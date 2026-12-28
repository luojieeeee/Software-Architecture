package com.jianai.member.domain;

/**
 * 会员账号状态。
 *
 * <p>冻结（风控/纠纷）时一切资金操作（充值/消费/退费/积分）均拒绝，
 * 查询放行——顾客应能看到「为什么被冻结」而非查询也 403。
 */
public enum MemberStatus {

    /** 正常 */
    ACTIVE(1, "正常"),

    /** 冻结（风控 / 纠纷处理中） */
    FROZEN(0, "已冻结");

    private final int code;

    private final String label;

    MemberStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActive() {
        return this == ACTIVE;
    }

    /** 数据库码值 → 枚举；未知值按冻结处理（fail-safe：脏数据不给过资金操作） */
    public static MemberStatus fromCode(Integer code) {
        if (code == null) {
            return FROZEN;
        }
        for (MemberStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return FROZEN;
    }
}
