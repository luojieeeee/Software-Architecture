package com.jianai.member.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 储值流水 Mapper（只 insert + select，无更新）。
 */
@Mapper
public interface BalanceLogMapper extends BaseMapper<BalanceLogPO> {
}
