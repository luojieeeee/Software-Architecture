package com.jianai.service.domain;

/**
 * 服务项目上架状态。
 */
public enum ServiceStatus {

    /** 上架中，可预约 */
    ON_SALE(1, "上架中"),

    /** 已下架，不可预约 */
    OFF_SALE(0, "已下架");

    private final int code;

    private final String label;

    ServiceStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ServiceStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (ServiceStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }
}
