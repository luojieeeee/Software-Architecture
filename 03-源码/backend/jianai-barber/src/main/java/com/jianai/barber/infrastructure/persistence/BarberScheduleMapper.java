package com.jianai.barber.infrastructure.persistence;

import com.jianai.barber.domain.BarberSchedule;
import com.jianai.barber.domain.BarberScheduleRepository;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface BarberScheduleMapper extends BarberScheduleRepository {
    @Override
    @Select("""
            SELECT barber_id, biz_date, start_time, end_time
            FROM t_br_schedule WHERE barber_id = #{barberId} AND biz_date BETWEEN #{from} AND #{through}
            """)
    List<BarberSchedule> findInRange(@Param("barberId") Long barberId, @Param("from") LocalDate from,
                                     @Param("through") LocalDate through);

    @Override
    @Insert("""
            INSERT INTO t_br_schedule (barber_id, biz_date, start_time, end_time)
            VALUES (#{barberId}, #{bizDate}, #{startTime,jdbcType=TIME}, #{endTime,jdbcType=TIME}) AS submitted
            ON DUPLICATE KEY UPDATE start_time = submitted.start_time, end_time = submitted.end_time
            """)
    void save(BarberSchedule schedule);

    @Override
    @Delete("DELETE FROM t_br_schedule WHERE barber_id = #{barberId} AND biz_date = #{date}")
    void delete(@Param("barberId") Long barberId, @Param("date") LocalDate date);
}
