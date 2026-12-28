package com.jianai.appointment.domain.payment;

/**
 * 支付单状态机（与预约状态机【正交】，见 04-数据架构视图.md §4.6.2）。
 *
 * <p>退款是「支付单」自身的生命周期，与「预约」生命周期相互独立演进，
 * 通过 {@code appointment_id} 关联。这样「已取消但未退款 / 已取消已退款」
 * 的语义可用两表 JOIN 精确表达，不会挤在同一个字段里。
 *
 * <p>状态迁移（全部经领域方法，禁止直接 set）：
 * <pre>
 *   CREATED ──pay()──▶ PAID
 *   CREATED ──markFailed()──▶ FAILED
 *   FAILED  ──pay()──▶ PAID            （失败后重试）
 *   PAID    ──refund()──▶ REFUNDED     （本地模拟同步退款）
 *   PAID    ──startRefund()──▶ REFUNDING ──finishRefund()──▶ REFUNDED （真实网关预留）
 * </pre>
 */
public enum PaymentStatus {

    CREATED(1, "待支付"),
    PAID(2, "已支付"),
    REFUNDING(3, "退款中"),
    REFUNDED(4, "已退款"),
    FAILED(5, "支付失败"),
    CLOSED(6, "已关闭");

    private final int code;
    private final String label;

    PaymentStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public boolean isPayable() {
        return this == CREATED || this == FAILED;
    }

    public static PaymentStatus fromCode(Integer code) {
        if (code == null) {
            return CREATED;
        }
        for (PaymentStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return CREATED;
    }
}
