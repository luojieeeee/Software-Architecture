package com.jianai.store.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 门店 Mapper。
 *
 * <p>刻意保持极简 —— 只用 MyBatis-Plus 的 {@link BaseMapper}，
 * 不写 XML、不写自定义 SQL。复杂统计查询（如经营报表）属于
 * report 模块，用单独的方法承载，避免这里堆砌业务 SQL。
 *
 * <p>逻辑删除：{@code StorePO.deleted} 上的 {@code @TableLogic} 让
 * MyBatis-Plus 自动为 select/update 附加 {@code deleted = 0}，
 * delete 自动改写为 UPDATE。仓储层无感知。
 */
@Mapper
public interface StoreMapper extends BaseMapper<StorePO> {
}
