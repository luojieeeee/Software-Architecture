package com.jianai.barber.domain;

/**
 * 技师职级。
 *
 * <p>职级影响可接单的服务类型（如总监才能做染烫），
 * 因此它是领域概念而非单纯的展示标签。
 */
public enum BarberLevel {

    /** 学徒，只能做基础洗剪吹 */
    APPRENTICE(1, "学徒"),

    /** 技师，常规项目 */
    BARBER(2, "技师"),

    /** 资深技师，可做染烫 */
    SENIOR(3, "资深技师"),

    /** 总监，全部项目 + 可带教 */
    DIRECTOR(4, "总监");

    private final int code;

    private final String label;

    BarberLevel(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 数据库码值 → 枚举 */
    public static BarberLevel fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (BarberLevel level : values()) {
            if (level.code == code) {
                return level;
            }
        }
        return null;
    }

    /** 是否可承接染烫类项目（职级 ≥ 资深） */
    public boolean canDoChemicalService() {
        return this.code >= SENIOR.code;
    }
}
