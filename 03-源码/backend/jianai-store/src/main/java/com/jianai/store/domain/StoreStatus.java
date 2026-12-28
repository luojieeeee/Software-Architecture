package com.jianai.store.domain;

/**
 * 门店状态。
 *
 * <p>刻意用枚举而非 0/1 整数 —— 见 04-数据架构视图.md §4.6：
 * 数据库列用 {@code TINYINT} + COMMENT 存储，但**领域层必须是有名字的类型**。
 * 在代码里写 {@code if (status == 1)} 是对读代码的人的惩罚。
 */
public enum StoreStatus {

    /** 营业中，可接受预约 */
    OPEN(1, "营业中"),

    /** 已停业，不可预约 */
    CLOSED(0, "已停业");

    private final int code;

    private final String label;

    StoreStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 数据库码值 → 枚举，未知值返回 null（由调用方决定是否抛错） */
    public static StoreStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (StoreStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }
}
