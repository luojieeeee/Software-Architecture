package com.jianai.queue.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 排队号 Mapper。继承 MyBatis-Plus {@link BaseMapper}，分页/条件查询均由框架提供，
 * 无需手写 LIMIT/SQL。
 */
@Mapper
public interface QueueTicketMapper extends BaseMapper<QueueTicketPO> {
}
