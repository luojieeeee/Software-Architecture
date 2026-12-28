package com.jianai.appointment.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 预约的七种状态及合法迁移。
 * 待确认、已确认、服务中占用预约时段。
 * 服务结束后，已付款进入已完成，未付款进入服务结束待支付。
 * 服务结束待支付在支付成功后进入已完成，技师可在等待支付期间接待下一位。
 * 退款状态由支付单单独记录。
 */
public enum AppointmentStatus {

    /** 待确认：顾客已下单，等待门店/技师确认 */
    PENDING(0, "待确认"),

    /** 已确认：门店已确认，等待到店 */
    CONFIRMED(1, "已确认"),

    /** 服务中：已到店并开始服务 */
    IN_SERVICE(2, "服务中"),

    /** 已完成：服务结束且已支付，终态 */
    COMPLETED(3, "已完成"),

    /** 已取消：终态 */
    CANCELED(4, "已取消"),

    /** 已爽约：顾客未到店且未取消，终态 */
    NO_SHOW(5, "已爽约"),

    AWAITING_PAYMENT(6, "服务结束待支付");

    private final int code;

    private final String label;

    AppointmentStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 合法迁移表。
     *
     * <p>用 EnumMap + EnumSet 而非 if-else 链：一眼能看完所有规则，
     * 新增状态时漏改某条路径的风险更低。
     */
    private static final Map<AppointmentStatus, Set<AppointmentStatus>> TRANSITIONS;

    static {
        Map<AppointmentStatus, Set<AppointmentStatus>> m = new EnumMap<>(AppointmentStatus.class);
        m.put(PENDING, EnumSet.of(CONFIRMED, CANCELED, NO_SHOW));
        m.put(CONFIRMED, EnumSet.of(IN_SERVICE, CANCELED, NO_SHOW));
        m.put(IN_SERVICE, EnumSet.of(COMPLETED, AWAITING_PAYMENT));
        m.put(AWAITING_PAYMENT, EnumSet.of(COMPLETED));
        m.put(COMPLETED, EnumSet.noneOf(AppointmentStatus.class));
        m.put(CANCELED, EnumSet.noneOf(AppointmentStatus.class));
        m.put(NO_SHOW, EnumSet.noneOf(AppointmentStatus.class));
        TRANSITIONS = m;
    }

    /**
     * 是否允许迁移到目标状态。
     *
     * @param target 目标状态
     * @return true 表示合法
     */
    public boolean canTransitionTo(AppointmentStatus target) {
        if (target == null) {
            return false;
        }
        return TRANSITIONS.get(this).contains(target);
    }

    /** 是否为终态（不可再变更） */
    public boolean isTerminal() {
        return TRANSITIONS.get(this).isEmpty();
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 数据库码值 → 枚举。未知值返回 null（调用方需决定兜底策略）。 */
    public static AppointmentStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (AppointmentStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }
}
