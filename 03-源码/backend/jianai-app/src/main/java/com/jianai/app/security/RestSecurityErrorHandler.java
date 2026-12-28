package com.jianai.app.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 认证/授权失败的 JSON 响应（401 / 403）。
 *
 * <p><b>为什么需要它：</b>Spring Security 默认的失败响应是
 * HTML 错误页或空 body，而前端统一解析 {@code Result<T>} 结构
 * （{@code code/message/data}）。不统一的话，前端要在
 * 「业务错误」和「安全错误」两套格式间来回切换。
 *
 * <p>注意 HTTP 状态码与业务码的关系：401/403 场景下 <b>HTTP 状态码
 * 就是 401/403</b>（这是 ADR-006 明确允许的例外，见 Result 的注释），
 * 同时 body 里的 {@code code} 也带 401/403，方便前端用任一路径判断。
 */
@Component
public class RestSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public RestSecurityErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 未登录 / 凭证无效 → 401 */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        write(response, HttpServletResponse.SC_UNAUTHORIZED, ErrorCode.UNAUTHORIZED);
    }

    /** 已登录但权限不足 → 403 */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        write(response, HttpServletResponse.SC_FORBIDDEN, ErrorCode.FORBIDDEN);
    }

    private void write(HttpServletResponse response, int httpStatus, ErrorCode errorCode)
            throws IOException {
        response.setStatus(httpStatus);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), Result.<Void>fail(errorCode));
    }
}
