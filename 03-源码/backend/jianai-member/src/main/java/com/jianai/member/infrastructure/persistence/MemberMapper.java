package com.jianai.member.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface MemberMapper extends BaseMapper<MemberPO> {
    @Insert("""
            INSERT INTO t_mbr_member (member_no, phone_masked, phone_hash, created_at, updated_at)
            VALUES (#{memberNo}, #{phoneMasked}, #{phoneHash}, NOW(), NOW())
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertProfile(MemberPO member);

    @Insert("""
            INSERT INTO t_mbr_account (member_id, level, balance, points, total_spend, status)
            VALUES (#{id}, #{level}, #{balance}, #{points}, #{totalSpend}, #{status})
            """)
    int insertAccount(MemberPO member);

    @Update("""
            UPDATE t_mbr_account a JOIN t_mbr_member m ON m.id = a.member_id
            SET a.balance = a.balance + #{amount}, a.version = a.version + 1, a.updated_at = NOW()
            WHERE a.member_id = #{id} AND a.version = #{version} AND a.status = 1 AND m.deleted = 0
            """)
    int atomicRecharge(@Param("id") Long id, @Param("amount") BigDecimal amount, @Param("version") int version);

    @Update("""
            UPDATE t_mbr_account a JOIN t_mbr_member m ON m.id = a.member_id
            SET a.balance = a.balance - #{amount}, a.total_spend = a.total_spend + #{amount},
                a.points = a.points + #{points}, a.level = #{level}, a.version = a.version + 1, a.updated_at = NOW()
            WHERE a.member_id = #{id} AND a.balance >= #{amount} AND a.version = #{version}
                AND a.status = 1 AND m.deleted = 0
            """)
    int atomicConsume(@Param("id") Long id, @Param("amount") BigDecimal amount, @Param("points") int points,
                      @Param("level") int level, @Param("version") int version);

    @Update("""
            UPDATE t_mbr_account a JOIN t_mbr_member m ON m.id = a.member_id
            SET a.balance = a.balance + #{amount}, a.total_spend = a.total_spend - #{amount},
                a.version = a.version + 1, a.updated_at = NOW()
            WHERE a.member_id = #{id} AND a.total_spend >= #{amount} AND a.version = #{version}
                AND a.status = 1 AND m.deleted = 0
            """)
    int atomicRefund(@Param("id") Long id, @Param("amount") BigDecimal amount, @Param("version") int version);

    @Update("""
            UPDATE t_mbr_account a JOIN t_mbr_member m ON m.id = a.member_id
            SET a.points = a.points - #{points}, a.version = a.version + 1, a.updated_at = NOW()
            WHERE a.member_id = #{id} AND a.points >= #{points} AND a.version = #{version}
                AND a.status = 1 AND m.deleted = 0
            """)
    int atomicDeductPoints(@Param("id") Long id, @Param("points") int points, @Param("version") int version);

    @Update("""
            UPDATE t_mbr_account a JOIN t_mbr_member m ON m.id = a.member_id
            SET a.status = #{status}, a.version = a.version + 1, a.updated_at = NOW()
            WHERE a.member_id = #{id} AND a.version = #{version} AND m.deleted = 0
            """)
    int changeStatus(@Param("id") Long id, @Param("status") int status, @Param("version") int version);
}
