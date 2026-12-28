package com.jianai.appointment.domain;

import java.time.LocalDate;

/**
 * 预约查询条件。
 *
 * @param storeId    门店 ID，null 表示不限（仅管理员可跨店查）
 * @param barberId   技师 ID，null 表示不限
 * @param memberId   会员 ID，null 表示不限
 * @param dateFrom   预约日期起（含），null 表示不限
 * @param dateTo     预约日期止（含），null 表示不限
 * @param status     状态过滤，null 表示全部
 * @param keyword    预约单号/会员手机号模糊搜索
 */
public record AppointmentQuery(Long storeId, Long barberId, Long memberId,
                               LocalDate dateFrom, LocalDate dateTo,
                               Integer status, String keyword, Boolean history) {

    public static AppointmentQuery empty() {
        return new AppointmentQuery(null, null, null, null, null, null, null, null);
    }
}
