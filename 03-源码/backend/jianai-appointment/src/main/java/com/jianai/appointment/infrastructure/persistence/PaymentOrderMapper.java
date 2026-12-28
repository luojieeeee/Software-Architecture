package com.jianai.appointment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 支付单 Mapper（继承 MyBatis-Plus BaseMapper，复用通用 CRUD 与分页）。
 */
@Mapper
public interface PaymentOrderMapper extends BaseMapper<PaymentOrderPO> {
}
