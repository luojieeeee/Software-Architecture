package com.jianai.appointment.domain.payment;

/**
 * 支付方式。余额支付扣减会员账户，退款原路回余额。
 * 模拟在线支付通过课堂演示网关完成。
 * 到店付款由顾客选定，再由所属门店店长或管理员确认收款。
 */
public enum PayType {

    BALANCE(1, "储值余额"),
    MOCK_ONLINE(2, "模拟在线支付"),
    CASH(3, "到店付款");

    private final int code;
    private final String label;

    PayType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static PayType fromCode(Integer code) {
        if (code == null) {
            return MOCK_ONLINE;
        }
        for (PayType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new com.jianai.common.exception.BizException(com.jianai.common.exception.ErrorCode.BAD_REQUEST, "无效的支付方式");
    }
}
