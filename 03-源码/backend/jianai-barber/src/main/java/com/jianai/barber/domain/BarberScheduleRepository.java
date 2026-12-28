package com.jianai.barber.domain;

import java.time.LocalDate;
import java.util.List;

public interface BarberScheduleRepository {
    List<BarberSchedule> findInRange(Long barberId, LocalDate from, LocalDate through);

    void save(BarberSchedule schedule);

    void delete(Long barberId, LocalDate date);
}
