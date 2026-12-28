package com.jianai.__MODULE__.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * __ENTITY__ 领域实体。
 *
 * <p>领域层纯净性约束：本类及其所在包**禁止**引入任何框架依赖
 * （org.springframework / com.baomidou / javax|jakarta.servlet / com.rabbitmq / org.apache.ibatis）。
 * 业务不变式与状态流转方法均定义在本层，保证可脱离容器做单元测试。
 */
public class __ENTITY__ {

    /** 主键 */
    private Long id;
    /** 业务字段：金额一律 BigDecimal，时间一律 LocalDateTime，主键一律 Long */
    private BigDecimal amount;
    private LocalDateTime createdAt;
    /** 乐观锁版本号（并发更新用） */
    private Integer version;
    /** 逻辑删除标记 */
    private Boolean deleted;

    /** 私有构造：强制通过工厂方法创建，保证不变式 */
    private __ENTITY__() {
    }

    /**
     * 创建 __ENTITY__（工厂方法，内含业务不变式校验）。
     *
     * @param request 创建请求
     * @return 新实体
     * @throws com.jianai.common.exception.BizException 当不变式被违反
     */
    public static __ENTITY__ create(__ENTITY__Request request) {
        // TODO: 校验不变式，例：金额不得为负
        // if (request.getAmount() != null && request.getAmount().signum() < 0) {
        //     throw new BizException(40001, "金额不得为负");
        // }
        __ENTITY__ e = new __ENTITY__();
        // e.amount = request.getAmount();
        e.createdAt = LocalDateTime.now();
        e.deleted = Boolean.FALSE;
        e.version = 1;
        return e;
    }

    // TODO: 状态流转方法示例（禁止外部裸改字段）
    // public void confirm() {
    //     if (this.status != Status.PENDING) throw new BizException(40901, "当前状态不可确认");
    //     this.status = Status.CONFIRMED;
    // }

    public Long getId() { return id; }
    public BigDecimal getAmount() { return amount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Integer getVersion() { return version; }
    public Boolean getDeleted() { return deleted; }
}
