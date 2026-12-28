package com.jianai.barber.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 技师 Mapper。
 */
@Mapper
public interface BarberMapper extends BaseMapper<BarberPO> {
    @Select("SELECT * FROM t_br_barber WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    BarberPO selectByIdForUpdate(Long id);
}
