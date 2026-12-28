package com.jianai.member.domain;

/**
 * 会员等级（FR-10）。
 *
 * <p><b>等级由累计消费决定，只升不降：</b>升级阈值见 {@link #forTotalSpend}。
 * 「只升不降」是有意的业务规则——顾客因一次退费被降级，体验上等同于
 * 惩罚，与会员体系「留存」的初衷相悖。退费只回退余额与累计消费，
 * 不动等级（等级重算时取 {@code max(当前等级, 累计消费对应等级)}）。
 *
 * <p><b>折扣率（{@link #discountRate()}）：</b>结算时服务标准价 × 折扣率 =
 * 会员价，由 {@code Member#calculateAmount} 类能力使用（MVP 阶段服务于
 * 「会员价展示」，支付单折扣在 payment 域实现后接入）。
 */
public enum MemberLevel {

    /** 普通会员：无门槛，无折扣 */
    NORMAL(0, "普通会员", "1.00"),

    /** 银卡：累计消费满 1,000 元，95 折 */
    SILVER(1, "银卡会员", "0.95"),

    /** 金卡：累计消费满 5,000 元，9 折 */
    GOLD(2, "金卡会员", "0.90"),

    /** 钻石：累计消费满 20,000 元，85 折 */
    DIAMOND(3, "钻石会员", "0.85");

    private final int code;

    private final String label;

    /** 折扣率字符串（构造时转 BigDecimal，避免每次结算重复解析） */
    private final java.math.BigDecimal discountRate;

    MemberLevel(int code, String label, String discountRate) {
        this.code = code;
        this.label = label;
        this.discountRate = new java.math.BigDecimal(discountRate);
    }

    /**
     * 按累计消费计算「应达到」的等级。
     *
     * <p>与 {@link #upgradeTo} 配合实现只升不降：
     * {@code level.upgradeTo(MemberLevel.forTotalSpend(totalSpend))}。
     */
    public static MemberLevel forTotalSpend(com.jianai.common.domain.Money totalSpend) {
        if (totalSpend == null) {
            return NORMAL;
        }
        double spend = totalSpend.amount().doubleValue();
        if (spend >= 20000) {
            return DIAMOND;
        }
        if (spend >= 5000) {
            return GOLD;
        }
        if (spend >= 1000) {
            return SILVER;
        }
        return NORMAL;
    }

    /** 只升不降的等级合并：返回两者中较高者 */
    public MemberLevel upgradeTo(MemberLevel target) {
        if (target == null) {
            return this;
        }
        return target.code > this.code ? target : this;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public java.math.BigDecimal getDiscountRate() {
        return discountRate;
    }

    /** 数据库码值 → 枚举；未知值兜底为 NORMAL（新会员默认等级） */
    public static MemberLevel fromCode(Integer code) {
        if (code == null) {
            return NORMAL;
        }
        for (MemberLevel level : values()) {
            if (level.code == code) {
                return level;
            }
        }
        return NORMAL;
    }
}
