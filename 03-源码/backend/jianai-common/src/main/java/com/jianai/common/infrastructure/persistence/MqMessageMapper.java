package com.jianai.common.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 本地消息表 Mapper。
 *
 * <p>{@link #selectDueMessages} 与 {@link #markRetry} 均为条件更新，
 * 重复执行不会产生重复投递记录外的副作用；真正的投递去重依靠
 * {@code uk_biz_key} 唯一索引（同键事件只会入队一次）。
 */
public interface MqMessageMapper extends BaseMapper<MqMessagePO> {

    /**
     * 捞出到期待投递消息（ Relay 每 5s 调用）。
     *
     * @param limit 单批上限，避免一次扫描过多长时间占用连接
     */
    @Select("""
            SELECT id, biz_key, exchange, routing_key, payload, status,
                   retry_count, next_retry_at, error_msg, created_at, updated_at
            FROM t_mq_message
            WHERE status = 'PENDING'
              AND (next_retry_at IS NULL OR next_retry_at <= #{now})
            ORDER BY id
            LIMIT #{limit}
            """)
    List<MqMessagePO> selectDueMessages(@Param("now") LocalDateTime now,
                                        @Param("limit") int limit);

    /**
     * 投递成功 → SENT。带 status 条件防止并发下重复置位（虽然单实例场景不会发生）。
     */
    @Update("UPDATE t_mq_message SET status = 'SENT', error_msg = NULL, updated_at = NOW() WHERE id = #{id} AND status = 'PENDING'")
    int markSent(@Param("id") Long id);

    /**
     * 投递失败 → 重试计数 +1，按退避策略延后下次投递；达到上限转 FAILED。
     *
     * @param nextRetryAt 下次可投递时间（指数退避由调用方计算）
     * @return 受影响行数
     */
    @Update("""
            UPDATE t_mq_message
            SET retry_count = retry_count + 1,
                next_retry_at = #{nextRetryAt},
                error_msg = #{errorMsg},
                status = IF(retry_count + 1 >= #{maxRetry}, 'FAILED', 'PENDING'),
                updated_at = NOW()
            WHERE id = #{id} AND status = 'PENDING'
            """)
    int markRetry(@Param("id") Long id,
                  @Param("nextRetryAt") LocalDateTime nextRetryAt,
                  @Param("errorMsg") String errorMsg,
                  @Param("maxRetry") int maxRetry);
}
