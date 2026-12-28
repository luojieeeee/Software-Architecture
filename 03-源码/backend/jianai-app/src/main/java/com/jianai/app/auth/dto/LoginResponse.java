package com.jianai.app.auth.dto;

import com.jianai.common.security.CurrentUser;

/**
 * 登录响应。
 *
 * @param token     JWT 访问令牌
 * @param tokenType 固定 "Bearer"，前端按 {@code Authorization: Bearer <token>} 回传
 * @param expiresIn 有效期（秒），前端可据此提前刷新
 * @param user      当前登录人信息
 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        CurrentUserResponse user
) {

    public static LoginResponse of(String token, long expiresInSeconds, CurrentUser user) {
        return new LoginResponse(token, "Bearer", expiresInSeconds,
                CurrentUserResponse.from(user));
    }
}
