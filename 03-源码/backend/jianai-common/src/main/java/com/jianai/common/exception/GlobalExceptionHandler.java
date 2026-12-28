package com.jianai.common.exception;

import com.jianai.common.result.Result;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 *
 * <p><b>职责边界</b>：处理通用异常、业务异常及 Controller 方法级
 * 授权异常；过滤器链中的 401/403 仍由 jianai-app 的安全入口点处理。
 *
 * <p><b>为什么不处理数据库唯一索引冲突：</b>
 * {@code DuplicateKeyException} 是基础设施细节，应在 infrastructure 层
 * 就被转换为领域异常（{@link ErrorCode#APPOINTMENT_SLOT_TAKEN}），
 * 而不是让它冒泡到通用兜底逻辑里 —— 否则 Controller 拿不到准确的业务语义。
 *
 * <p><b>安全要求</b>：500 兜底绝不向前端返回堆栈或 SQL 片段，
 * 只记录到服务端日志（NFR-08）。
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler {

    // ==================== 业务异常 ====================

    /**
     * 业务规则违反。
     *
     * <p>用 warn 而非 error：这是**预期内**的失败（时段被抢、状态非法），
     * 记 error 会淹没真实故障日志，导致真正的问题被埋掉。
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e) {
        log.warn("业务异常 code={} msg={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    // ==================== 参数校验类 → 400 ====================

    /** @Valid @RequestBody 校验失败（最常见） */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::formatFieldError)
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", detail);
        return Result.fail(ErrorCode.BAD_REQUEST, detail);
    }

    /** @Valid 表单对象 / query 参数绑定失败 */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::formatFieldError)
                .collect(Collectors.joining("; "));
        log.warn("参数绑定失败: {}", detail);
        return Result.fail(ErrorCode.BAD_REQUEST, detail);
    }

    /** @Validated 在方法参数上（如 @RequestParam @NotNull） */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException e) {
        String detail = e.getConstraintViolations().stream()
                .map(GlobalExceptionHandler::formatViolation)
                .collect(Collectors.joining("; "));
        log.warn("约束校验失败: {}", detail);
        return Result.fail(ErrorCode.BAD_REQUEST, detail);
    }

    /** 缺必填 query 参数，如 ?storeId= 未传 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        String detail = "缺少必填参数 " + e.getParameterName() + "（" + e.getParameterType() + "）";
        log.warn("{}", detail);
        return Result.fail(ErrorCode.BAD_REQUEST, detail);
    }

    /** 类型不匹配，如 page=abc 传给 Long */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        String detail = "参数 " + e.getName() + " 类型错误，期望 "
                + (e.getRequiredType() == null ? "?" : e.getRequiredType().getSimpleName());
        log.warn("{}", detail);
        return Result.fail(ErrorCode.BAD_REQUEST, detail);
    }

    /** 请求体不是合法 JSON / 反序列化失败 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return Result.fail(ErrorCode.BAD_REQUEST, "请求体格式错误");
    }

    /** HTTP 方法不匹配，如对 GET 接口发了 POST */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        String detail = "不支持的请求方法 " + e.getMethod();
        log.warn("{}", detail);
        return Result.fail(ErrorCode.BAD_REQUEST, detail);
    }

    // ==================== 方法级授权 → 403 ====================

    /**
     * {@code @PreAuthorize} 在 Controller 方法内抛出的权限异常。
     * 必须显式处理，否则会被下方的 Exception 兜底误报为 500。
     */
    @ExceptionHandler(AccessDeniedException.class)
    public Result<Void> handleAccessDenied(AccessDeniedException e) {
        log.warn("接口权限不足: {}", e.getMessage());
        return Result.fail(ErrorCode.FORBIDDEN);
    }

    // ==================== 兜底 → 500 ====================

    /**
     * 未预期的系统异常。
     *
     * <p><b>必须记 error + 堆栈</b>：这类是真实故障，需要完整现场。
     * 但返回给前端的只有固定文案，绝不外泄内部信息。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnexpected(Exception e) {
        log.error("系统未预期异常", e);
        return Result.fail(ErrorCode.INTERNAL_ERROR);
    }

    // ==================== 私有工具 ====================

    private static String formatFieldError(FieldError fe) {
        return fe.getField() + " " + fe.getDefaultMessage();
    }

    private static String formatViolation(ConstraintViolation<?> v) {
        String path = v.getPropertyPath() == null ? "?" : v.getPropertyPath().toString();
        // propertyPath 形如 "createStore.name"，取最后一段更易读
        int idx = path.lastIndexOf('.');
        String field = idx >= 0 ? path.substring(idx + 1) : path;
        return field + " " + v.getMessage();
    }
}
