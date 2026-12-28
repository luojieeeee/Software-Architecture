package com.jianai.app.security;

import com.jianai.common.security.CurrentUser;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
/**
 * JWT 认证过滤器（RBAC 三层中的第 ① 层，03-逻辑架构视图.md §3.3.4）。
 *
 * <p>职责单一：从 {@code Authorization: Bearer <token>} 中解析出
 * {@link CurrentUser}，塞进 {@link SecurityContextHolder}。
 * <b>不做任何权限判断</b> —— 那是第 ② 层 {@code @PreAuthorize} 的事。
 *
 * <p><b>Token 缺失或非法时为何不直接返回 401：</b>
 * 公开接口（浏览门店/服务/技师）允许匿名访问，此时本来就没有 Token。
 * 因此过滤器对无 Token 的请求静默放行，由后续的授权规则决定是否拒绝；
 * 只有「带了 Token 但 Token 无效」才立即 401 —— 这说明客户端自以为
 * 已登录，必须让它知道凭证失效。
 *
 * <p>权限同时映射为两种 authority：权限码本身（供 {@code hasAuthority}）
 * 与 {@code ROLE_<角色>}（供 {@code hasRole}），两种写法都支持。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Authorization 头前缀，大小写不敏感按 RFC 7235 */
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final com.jianai.app.auth.application.AuthApplicationService authentication;
    private final AuthenticationEntryPoint authenticationEntryPoint;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   AuthenticationEntryPoint authenticationEntryPoint,
                                   com.jianai.app.auth.application.AuthApplicationService authentication) {
        this.jwtService = jwtService;
        this.authentication = authentication;
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        String token = resolveToken(request);

        if (!StringUtils.hasText(token)) {
            // 无 Token：匿名请求，放行给授权规则处理
            filterChain.doFilter(request, response);
            return;
        }

        try {
            CurrentUser user = jwtService.parse(token);
            authentication.validateSession(user);
            List<GrantedAuthority> authorities = new ArrayList<>();
            user.permissions().forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
            authorities.add(new SimpleGrantedAuthority("ROLE_" + user.role()));

            SecurityContextHolder.getContext()
                    .setAuthentication(new CurrentUserAuthentication(user, authorities));
        } catch (JwtException e) {
            // 带了 Token 却解析失败 = 凭证无效/过期，明确告知客户端
            SecurityContextHolder.clearContext();
            authenticationEntryPoint.commence(request, response,
                    new InsufficientAuthenticationException("登录凭证无效或已过期", e));
            return;
        }

        filterChain.doFilter(request, response);
    }

    /** 从请求头取出 Bearer Token；没有则返回 null */
    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(header) || !header.regionMatches(true, 0, BEARER_PREFIX, 0,
                BEARER_PREFIX.length())) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return StringUtils.hasText(token) ? token : null;
    }
}
