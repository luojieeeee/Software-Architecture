package com.jianai.app.security;

import com.jianai.common.security.CurrentUser;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

/**
 * 已认证的登录态（principal 就是 {@link CurrentUser}）。
 *
 * <p>不直接用 {@code UsernamePasswordAuthenticationToken}：那个类的语义是
 * 「用户名 + 密码凭证」，而认证完成后密码早已丢弃，留着一个 null 的
 * credentials 字段容易误导。本类只表达「这个请求带着谁的身份」。
 *
 * <p>{@link com.jianai.common.security.CurrentUserHolder} 靠
 * {@code getPrincipal() instanceof CurrentUser} 识别登录态，
 * 因此 principal 必须是 CurrentUser 本身。
 */
public class CurrentUserAuthentication extends org.springframework.security.authentication.AbstractAuthenticationToken {

    private final CurrentUser user;

    public CurrentUserAuthentication(CurrentUser user,
                                     Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.user = user;
        // 凭证已由 JWT 签名保证，构造完成即视为已认证
        setAuthenticated(true);
    }

    @Override
    public Object getPrincipal() {
        return user;
    }

    /** 认证完成后不保留凭证 */
    @Override
    public Object getCredentials() {
        return null;
    }

    public CurrentUser getUser() {
        return user;
    }
}
