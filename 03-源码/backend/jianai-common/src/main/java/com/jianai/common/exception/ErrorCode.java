package com.jianai.common.exception;

/**
 * 全局错误码。
 *
 * <p>编码规则（见 03-逻辑架构视图.md §3.5）：
 * <table>
 *   <tr><td>200</td><td>成功</td></tr>
 *   <tr><td>400~500</td><td>沿用 HTTP 语义，由框架/基础设施抛出</td></tr>
 *   <tr><td>1000+</td><td>预约域业务错误</td></tr>
 *   <tr><td>2000+</td><td>会员域业务错误</td></tr>
 *   <tr><td>3000+</td><td>门店/技师域业务错误</td></tr>
 *   <tr><td>4000+</td><td>排队域业务错误</td></tr>
 *   <tr><td>5000+</td><td>认证/权限域错误</td></tr>
 * </table>
 *
 * <p>新增错误码时请追加到对应区间末尾，**不要重排序号**（序号会被日志和
 * 前端错误码映射表引用，重排等于破坏兼容性）。
 */
public enum ErrorCode {

    // ==================== 通用 ====================
    SUCCESS(200, "ok"),

    /** 请求参数校验失败（@Valid 触发） */
    BAD_REQUEST(400, "请求参数错误"),

    /** 未登录 / Token 缺失或过期 */
    UNAUTHORIZED(401, "未登录或登录已过期"),

    /** 已登录但权限不足 */
    FORBIDDEN(403, "无权限访问"),

    /** 资源不存在 */
    NOT_FOUND(404, "资源不存在"),

    /** 并发冲突 / 状态冲突 */
    CONFLICT(409, "数据冲突"),

    /** 系统内部错误 */
    INTERNAL_ERROR(500, "系统内部错误，请稍后重试"),

    // ==================== 1000+ 预约域 ====================

    /** 预约时段已被占用（并发抢锁失败的第二道防线，NFR-03） */
    APPOINTMENT_SLOT_TAKEN(1001, "该时段已被预约，请选择其他时段"),

    /** 预约记录不存在 */
    APPOINTMENT_NOT_FOUND(1002, "预约记录不存在"),

    /** 状态机不允许的迁移（ADR：一切状态变更必须经领域方法） */
    APPOINTMENT_ILLEGAL_STATE(1003, "当前预约状态不允许此操作"),

    /** 不在门店营业时间内 */
    APPOINTMENT_OUT_OF_BUSINESS_HOURS(1004, "所选时间不在门店营业时间内"),

    /** 预约时间已过，无法操作 */
    APPOINTMENT_TIME_PASSED(1005, "预约时间已过，无法操作"),

    /** 顾客在同一时段已有其他预约 */
    APPOINTMENT_DUPLICATE_FOR_CUSTOMER(1006, "您在该时段已有预约"),

    // ==================== 2000+ 会员域 ====================

    /** 会员不存在 */
    MEMBER_NOT_FOUND(2001, "会员不存在"),

    /** 储值余额不足 */
    MEMBER_BALANCE_NOT_ENOUGH(2002, "储值余额不足"),

    /** 会员账号已存在 */
    MEMBER_ACCOUNT_EXISTS(2003, "该手机号已注册"),

    /** 会员账号已冻结（风控 / 纠纷处理中），禁止资金操作 */
    MEMBER_FROZEN(2004, "会员账号已冻结，暂不支持资金操作"),

    /** 退费金额超出累计消费（防退费穿底） */
    MEMBER_REFUND_EXCEEDED(2005, "退费金额超出累计消费"),

    // ==================== 3000+ 门店/技师域 ====================

    /** 门店不存在或已停业 */
    STORE_NOT_FOUND(3001, "门店不存在或已停业"),

    /** 门店编码重复 */
    STORE_CODE_EXISTS(3002, "门店编码已存在"),

    /** 技师不存在或未在岗 */
    BARBER_NOT_FOUND(3003, "技师不存在或未在岗"),

    /** 技师当日排班已满 */
    BARBER_SCHEDULE_FULL(3004, "技师当日排班已满"),

    /** 服务项目不存在或已下架 */
    SERVICE_NOT_FOUND(3005, "服务项目不存在或已下架"),

    // ==================== 4000+ 排队域 ====================

    /** 排队记录不存在 */
    QUEUE_NOT_FOUND(4001, "排队记录不存在"),

    /** 顾客已在队列中 */
    QUEUE_ALREADY_IN(4002, "您已在排队队列中"),

    /** 叫号时无人等待 */
    QUEUE_EMPTY(4003, "当前没有等待中的顾客"),

    // ==================== 5000+ 认证/权限域 ====================

    /** 账号或密码错误 */
    AUTH_BAD_CREDENTIALS(5001, "账号或密码错误"),

    /** 账号已被禁用 */
    AUTH_ACCOUNT_DISABLED(5002, "账号已被禁用"),

    /** Token 无效 */
    AUTH_TOKEN_INVALID(5003, "登录凭证无效，请重新登录"),

    /** Token 已过期 */
    AUTH_TOKEN_EXPIRED(5004, "登录已过期，请重新登录"),

    /** 角色无权访问（RBAC 菜单级/路由级/数据级三道防线之后仍拒绝） */
    AUTH_ROLE_DENIED(5005, "当前角色无权执行此操作"),

    /** 数据隔离：跨门店访问他人数据 */
    AUTH_STORE_SCOPE_DENIED(5006, "无权访问其他门店的数据");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
