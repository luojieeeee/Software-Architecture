package com.jianai.barber.domain;

/**
 * 技师在岗状态（C2 状态流转场景）。
 *
 * <p>状态迁移规则：
 * <pre>
 *   休息(OFF_DUTY) ⇄ 在岗(ON_DUTY) → 离职(RESIGNED)
 * </pre>
 * 离职是**终态**，不可逆（要恢复只能重新建档，保留审计痕迹）。
 */
public enum BarberStatus {

    /** 在岗，可被顾客预约 */
    ON_DUTY(1, "在岗"),

    /** 休息，不接受新预约但已有预约仍有效 */
    OFF_DUTY(0, "休息"),

    /** 离职，终态 */
    RESIGNED(2, "已离职");

    private final int code;

    private final String label;

    BarberStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static BarberStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (BarberStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }
}
