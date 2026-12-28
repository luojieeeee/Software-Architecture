package com.jianai.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * 当前登录人的静态访问器。
 *
 * <p><b>为什么用静态方法而不是注入 Bean：</b>
 * 数据级过滤散落在各业务模块的 Service 方法里，若改为注入，
 * 每个 Service 都要多一个构造参数；且领域对象（如 {@code Appointment}）
 * 根本无法注入。安全上下文本质是线程本地状态，静态读取最直接。
 *
 * <p><b>线程安全性：</b>Spring Security 的 {@link SecurityContextHolder}
 * 默认策略是 {@code ThreadLocal}，每个请求一个线程，互不干扰。
 *
 * <p><b>空安全：</b>未登录、匿名请求、非本系统签发的 Token 都会返回
 * {@link Optional#empty()}，调用方需自行决定是拒绝还是放行
 * （公开接口不应因读取失败而 500）。
 */
public final class CurrentUserHolder {

    private CurrentUserHolder() {
    }

    /** 当前登录人；未登录时返回 empty */
    public static Optional<CurrentUser> get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof CurrentUser currentUser) {
            return Optional.of(currentUser);
        }
        return Optional.empty();
    }

    /** 当前登录人；未登录时返回匿名上下文（权限集合为空） */
    public static CurrentUser getOrAnonymous() {
        return get().orElseGet(CurrentUser::anonymous);
    }

    /** 是否已登录 */
    public static boolean isAuthenticated() {
        return get().isPresent();
    }
}
