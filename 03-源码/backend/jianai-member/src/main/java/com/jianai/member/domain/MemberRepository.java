package com.jianai.member.domain;

import com.jianai.common.domain.Money;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 会员仓储端口（domain 定义，infrastructure 实现 —— 依赖倒置）。
 *
 * <p><b>为什么资金操作不走 save() 而单独定义原子方法：</b>
 * 「读 → 改内存 → 写回」的 save 模式在并发扣减下会丢更新
 * （两个请求各自基于旧余额算出相同的扣后余额，后写者覆盖先写者）。
 * R-3 的对策是<b>原子条件更新</b>：把「扣减 + 校验 + 版本递增」压成
 * 一条 SQL，由数据库串行执行。因此本端口把 consume/refund/recharge
 * 建模为带条件的原子操作，返回受影响行数让应用层判别并发失败。
 *
 * <p><b>流水为什么有单独的 insert 而非 ORM 级联：</b>流水是独立
 * 聚合（只增不改的审计事实），与会员聚合是「同事务」而非「同聚合」
 * 关系。级联保存会把审计记录的命运绑到聚合上，与「只增不改」冲突。
 */
public interface MemberRepository {

    /** 新增或更新（字段级更新走 MP 乐观锁；资金变动必须走下方原子方法） */
    Member save(Member member);

    Optional<Member> findById(Long id);

    /** 按手机号哈希检索（不明文查询，合规 §1.5） */
    Optional<Member> findByPhoneHash(String phoneHash);

    boolean existsByPhoneHash(String phoneHash);

    /** 管理端分页（keyword 匹配会员编号/脱敏手机号） */
    MemberSlice page(int current, int size, String keyword, MemberLevel level, MemberStatus status);

    /** 当日会员编号最大序号（生成器用；撞唯一索引时由应用层重试） */
    int maxSeqToday(LocalDate date);

    // ==================== 原子资金操作（R-3 核心） ====================

    /**
     * 原子充值：{@code balance = balance + amount}（version 校验）。
     *
     * @return 受影响行数；0 = version 已被他人推进（并发建档/改态冲突）
     */
    int atomicRecharge(Long id, java.math.BigDecimal amount, int version);

    /**
     * 原子消费：{@code balance = balance - amount WHERE balance >= amount}，
     * 同时累计消费 + 赠积分（单条语句保证三个字段一致前进）。
     *
     * @return 受影响行数；0 = 余额不足 **或** version 冲突，调用方需重读判别
     */
    int atomicConsume(Long id, java.math.BigDecimal amount, int earnPoints, MemberLevel level, int version);

    /**
     * 原子退费：{@code balance = balance + amount WHERE total_spend >= amount}
     * （累计消费同步回退，防止退费穿底）。
     *
     * @return 受影响行数；0 = 超出累计消费 **或** version 冲突
     */
    int atomicRefund(Long id, java.math.BigDecimal amount, int version);

    /**
     * 原子积分扣减：{@code points = points - ? WHERE points >= ?}。
     *
     * @return 受影响行数；0 = 积分不足 **或** version 冲突
     */
    int atomicDeductPoints(Long id, int points, int version);

    // ==================== 流水（与资金操作同事务） ====================

    void insertBalanceLogs(List<BalanceLog> logs);

    void insertPointLogs(List<PointLog> logs);

    /** 储值流水（按时间倒序，管理端/顾客端对账） */
    List<BalanceLog> findBalanceLogs(Long memberId);

    /** 积分流水（按时间倒序） */
    List<PointLog> findPointLogs(Long memberId);
}
