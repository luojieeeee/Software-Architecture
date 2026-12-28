package com.jianai.app.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 登录请求。
 *
 * @param username 登录名
 * @param password 明文密码（仅在本对象中存在，立即用于 BCrypt 比对后丢弃）
 */
@Schema(description = "登录请求")
public record LoginRequest(

        @Schema(description = "登录名", example = "manager01")
        @NotBlank(message = "登录名不能为空")
        @Size(max = 32, message = "登录名最长 32 个字符")
        String username,

        @Schema(description = "密码", example = "manager123")
        @NotBlank(message = "密码不能为空")
        @Size(max = 64, message = "密码最长 64 个字符")
        String password
) {
}
