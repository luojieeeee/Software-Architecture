package com.jianai.barber.domain;

/**
 * 技师查询条件。
 *
 * @param storeId 门店 ID，null 表示不限门店（仅管理员可跨店查）
 * @param keyword 姓名/手机号模糊搜索
 * @param status  在岗状态过滤，null 表示不限
 * @param level   职级过滤，null 表示不限
 */
public record BarberQuery(Long storeId, String keyword, Integer status, Integer level) {

    public static BarberQuery empty() {
        return new BarberQuery(null, null, null, null);
    }
}
