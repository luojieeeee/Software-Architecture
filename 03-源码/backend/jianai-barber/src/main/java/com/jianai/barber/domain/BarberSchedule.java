package com.jianai.barber.domain;

import java.time.LocalDate;
import java.time.LocalTime;

/** 一个营业日的排班覆盖。两个时间均为空时表示休息。 */
public record BarberSchedule(Long barberId, LocalDate bizDate, LocalTime startTime, LocalTime endTime) {
}
