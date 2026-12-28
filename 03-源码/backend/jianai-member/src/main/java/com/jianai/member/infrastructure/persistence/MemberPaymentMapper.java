package com.jianai.member.infrastructure.persistence;

import com.jianai.member.domain.MemberCard;
import com.jianai.member.domain.MemberConsumption;
import org.apache.ibatis.annotations.*;
import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface MemberPaymentMapper {
    @Select("SELECT member_id FROM t_mbr_account WHERE member_id = #{id} FOR UPDATE")
    Long lockAccount(Long id);

    @Select("SELECT * FROM t_mbr_card WHERE member_id = #{id}")
    MemberCard findCard(Long id);

    @Insert("INSERT IGNORE INTO t_mbr_card(member_id, source_biz_no) VALUES(#{id}, #{bizNo})")
    void openCard(@Param("id") Long id, @Param("bizNo") String bizNo);

    @Select("SELECT amount FROM t_mbr_recharge_order WHERE member_id = #{id} AND biz_no = #{bizNo}")
    BigDecimal findRecharge(@Param("id") Long id, @Param("bizNo") String bizNo);

    @Insert("INSERT INTO t_mbr_recharge_order(member_id, biz_no, amount) VALUES(#{id}, #{bizNo}, #{amount})")
    void recordRecharge(@Param("id") Long id, @Param("bizNo") String bizNo, @Param("amount") BigDecimal amount);

    @Select("SELECT * FROM t_mbr_consumption WHERE payment_no = #{paymentNo}")
    MemberConsumption findConsumption(String paymentNo);

    @Insert("""
            INSERT INTO t_mbr_consumption(member_id, payment_no, appointment_no, store_id, service_name,
                pay_type, amount, earned_points, account_settled) VALUES(#{memberId}, #{paymentNo}, #{appointmentNo},
                #{storeId}, #{serviceName}, #{payType}, #{amount}, #{earnedPoints}, COALESCE(#{accountSettled},1))
            """)
    void insertConsumption(MemberConsumption consumption);

    @Update("UPDATE t_mbr_consumption SET refunded = 1, refunded_at = NOW(6) WHERE payment_no = #{paymentNo} AND refunded = 0")
    void markRefunded(String paymentNo);

    @Select("SELECT * FROM t_mbr_consumption WHERE member_id = #{id} ORDER BY created_at DESC, id DESC")
    List<MemberConsumption> findConsumptions(Long id);

    @Update("""
            UPDATE t_mbr_account SET balance = balance - #{balanceDebit}, total_spend = total_spend + #{amount},
                points = points + #{points}, level = GREATEST(level, #{level}), version = version + 1
            WHERE member_id = #{id} AND status = 1 AND balance >= #{balanceDebit}
            """)
    int settleAccount(@Param("id") Long id, @Param("amount") BigDecimal amount,
                      @Param("balanceDebit") BigDecimal balanceDebit, @Param("points") int points, @Param("level") int level);

    @Update("""
            UPDATE t_mbr_account SET balance = balance + #{balanceCredit}, total_spend = GREATEST(0, total_spend - #{amount}),
                points = points - #{points}, version = version + 1
            WHERE member_id = #{id} AND points >= #{points}
            """)
    int refundAccount(@Param("id") Long id, @Param("amount") BigDecimal amount,
                      @Param("balanceCredit") BigDecimal balanceCredit, @Param("points") int points);
}
