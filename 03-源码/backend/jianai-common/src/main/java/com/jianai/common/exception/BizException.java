package com.jianai.common.exception;

/**
 * 业务异常。
 *
 * <p><b>什么时候抛：</b>业务规则被违反时（时段被占、状态非法、余额不足）。
 * <b>什么时候不抛：</b>参数格式错误用 Bean Validation（@Valid），
 * 系统级故障用 Spring 原生异常，都不要转成 BizException ——
 * 否则 {@code GlobalExceptionHandler} 无法区分该返回 400 还是 500。
 *
 * <p><b>设计要点：</b>继承 {@link RuntimeException} 而非受检异常。
 * 四层架构中业务异常会跨越 application → controller 边界，
 * 用受检异常会强制每层都写 throws，污染接口签名。
 *
 * @see com.jianai.common.exception.GlobalExceptionHandler
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 业务码，见 {@link ErrorCode} */
    private final int code;

    /** 可读的错误描述 */
    private final String message;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage();
    }

    /** 带补充信息的构造，如 "该时段已被预约：2026-10-25 14:00" */
    public BizException(ErrorCode errorCode, String detail) {
        super(errorCode.getMessage() + "：" + detail);
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage() + "：" + detail;
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
        this.message = message;
    }

    /** 包装底层异常，保留 cause 便于排查（如 DB 唯一索引冲突转为时段已占） */
    public BizException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage();
    }

    @Override
    public String getMessage() {
        return message;
    }

    public int getCode() {
        return code;
    }
}
