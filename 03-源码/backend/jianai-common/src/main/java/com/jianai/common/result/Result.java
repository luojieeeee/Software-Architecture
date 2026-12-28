package com.jianai.common.result;

import com.jianai.common.exception.ErrorCode;

import java.io.Serializable;
import java.time.Instant;

/**
 * 统一 REST 返回体。
 *
 * <p>设计约定（见 03-逻辑架构视图.md §3.5 接口定义、05-开发架构视图.md §5.7）：
 * <ul>
 *   <li><b>业务码与 HTTP 状态码分离</b>：{@link #code} 是业务码，
 *       HTTP 状态码统一为 200（除认证/权限等由 Security 处理的场景）。
 *       这样前端只需解析一个字段，避免两套码打架。</li>
 *   <li>禁止在 Controller 里直接 {@code new Result(...)}，一律用静态工厂方法。</li>
 *   <li>{@code data} 为泛型，列表/对象均可；分页场景请用 {@link PageResult}。</li>
 * </ul>
 *
 * @param <T> 数据类型
 */
public final class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 业务码，成功固定 200，失败见 {@link ErrorCode} */
    private final int code;

    /** 提示信息，成功为 "ok"，失败为可读的错误描述 */
    private final String message;

    /** 业务数据，失败时为 null */
    private final T data;

    /** 服务端时间戳（毫秒），便于客户端排查时区/延迟问题 */
    private final long timestamp;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.timestamp = Instant.now().toEpochMilli();
    }

    // ==================== 成功 ====================

    /** 无数据的成功响应 */
    public static <T> Result<T> ok() {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), null);
    }

    /** 带数据的成功响应 */
    public static <T> Result<T> ok(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data);
    }

    /** 带数据与自定义提示的成功响应 */
    public static <T> Result<T> ok(T data, String message) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), message, data);
    }

    // ==================== 失败 ====================

    /** 使用预定义错误码 */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /** 使用预定义错误码 + 追加自定义信息（如 "该时段已被预约：2026-10-25 14:00"） */
    public static <T> Result<T> fail(ErrorCode errorCode, String detail) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage() + "：" + detail, null);
    }

    /** 自定义业务码与信息（慎用，优先复用 ErrorCode） */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    // ==================== 判断 ====================

    /** 是否成功 */
    public boolean isSuccess() {
        return this.code == ErrorCode.SUCCESS.getCode();
    }

    // ==================== getter ====================

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "Result{code=" + code + ", message='" + message + "', data=" + data
                + ", timestamp=" + timestamp + '}';
    }
}
