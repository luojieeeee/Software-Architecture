package com.jianai.appointment.domain;

import java.util.Collections;
import java.util.List;

/**
 * 预约分页查询结果。
 *
 * @param total   总记录数
 * @param content 当前页数据
 */
public record AppointmentSlice(long total, List<Appointment> content) {

    public AppointmentSlice {
        content = content == null ? Collections.emptyList() : List.copyOf(content);
    }

    public static AppointmentSlice empty() {
        return new AppointmentSlice(0L, Collections.emptyList());
    }
}
