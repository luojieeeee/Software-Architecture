package com.jianai.app.auth.dto;

import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.DataScope;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 当前登录人信息（登录响应与「我是谁」接口共用）。
 *
 * <p>不含密码哈希等敏感字段。
 */
public record CurrentUserResponse(
        Long userId,
        String username,
        String role,
        String dataScope,
        Long storeId,
        Long barberId,
        Long memberId,
        Set<String> permissions
) {

    public static CurrentUserResponse from(CurrentUser user) {
        return new CurrentUserResponse(
                user.userId(),
                user.username(),
                user.role(),
                user.dataScope().name(),
                user.storeId(),
                user.barberId(),
                user.memberId(),
                new LinkedHashSet<>(user.permissions()));
    }

    /** 数据范围的中文说明（前端展示用） */
    public String dataScopeLabel() {
        DataScope scope = DataScope.fromCode(dataScope);
        return switch (scope) {
            case ALL -> "全域数据";
            case STORE -> "本店数据";
            case SELF -> "本人数据";
        };
    }
}
