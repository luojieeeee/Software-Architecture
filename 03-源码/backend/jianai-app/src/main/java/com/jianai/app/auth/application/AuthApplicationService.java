package com.jianai.app.auth.application;

import com.jianai.app.auth.dto.CurrentUserResponse;
import com.jianai.app.auth.dto.LoginRequest;
import com.jianai.app.auth.dto.LoginResponse;
import com.jianai.app.infrastructure.persistence.SysUserMapper;
import com.jianai.app.infrastructure.persistence.SysUserPO;
import com.jianai.app.infrastructure.persistence.SysUserRoleMapper;
import com.jianai.app.infrastructure.persistence.SysRolePermMapper;
import com.jianai.app.security.JwtService;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.security.CurrentUser;
import com.jianai.common.security.CurrentUserHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * 认证应用服务（ADR-006 的登录用例）。
 *
 * <p><b>错误信息刻意模糊：</b>「账号不存在」与「密码错误」都返回
 * {@link ErrorCode#AUTH_BAD_CREDENTIALS}。若区分两者，攻击者可以用
 * 登录接口枚举出系统里有哪些账号。
 *
 * <p>JWT 保存身份与权限快照，每次请求核对账号状态、版本、档案绑定及当前权限。
 * 禁用和权限变更会拒绝旧凭证，重新启用后仍需重新登录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthApplicationService {

    /** MVP 按单角色设计：取第一个角色。多角色时取最高权限角色 */
    private static final int PRIMARY_ROLE_INDEX = 0;

    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRolePermMapper sysRolePermMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /**
     * 登录并签发 JWT。
     *
     * @throws BizException AUTH_BAD_CREDENTIALS 账号或密码错误
     * @throws BizException AUTH_ACCOUNT_DISABLED 账号被禁用
     * @throws BizException AUTH_ROLE_DENIED      账号未分配角色
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        SysUserPO user = sysUserMapper.findByUsername(request.username());

        // 先判空再比对：BCrypt 的 matches 不接受 null 原始密码
        if (user == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("登录失败：账号或密码错误 username={}", request.username());
            throw new BizException(ErrorCode.AUTH_BAD_CREDENTIALS);
        }
        if (!user.isEnabled()) {
            log.warn("登录失败：账号已禁用 username={}", request.username());
            throw new BizException(ErrorCode.AUTH_ACCOUNT_DISABLED);
        }

        List<String> roleCodes = sysUserRoleMapper.findRoleCodesByUserId(user.getId());
        if (roleCodes.isEmpty()) {
            log.warn("登录失败：账号未分配角色 userId={}", user.getId());
            throw new BizException(ErrorCode.AUTH_ROLE_DENIED, "账号未分配角色，请联系管理员");
        }

        String role = roleCodes.get(PRIMARY_ROLE_INDEX);
        List<String> permCodes = sysRolePermMapper.findPermCodesByRoleCodes(roleCodes);

        CurrentUser currentUser = new CurrentUser(
                user.getId(),
                user.getUsername(),
                role,
                user.getStoreId(),
                user.getBarberId(),
                user.getMemberId(),
                new LinkedHashSet<>(permCodes), user.getVersion());

        String token = jwtService.issue(currentUser);
        log.info("登录成功 userId={} role={} storeId={} perms={}",
                user.getId(), role, user.getStoreId(), permCodes.size());

        return LoginResponse.of(token, jwtService.getExpiration().toSeconds(), currentUser);
    }

    /** 每次受保护请求核对账号状态、凭证版本、档案归属和当前权限。 */
    @Transactional(readOnly = true)
    public void validateSession(CurrentUser principal) {
        SysUserPO user = sysUserMapper.findSessionUser(principal.userId());
        if (user == null || !user.isEnabled() || principal.credentialVersion() == null
                || !java.util.Objects.equals(user.getVersion(), principal.credentialVersion())
                || !java.util.Objects.equals(user.getUsername(), principal.username())
                || !java.util.Objects.equals(user.getStoreId(), principal.storeId())
                || !java.util.Objects.equals(user.getBarberId(), principal.barberId())
                || !java.util.Objects.equals(user.getMemberId(), principal.memberId())) {
            throw new io.jsonwebtoken.JwtException("账号状态已变更，请重新登录");
        }
        List<String> roles = sysUserRoleMapper.findRoleCodesByUserId(user.getId());
        if (roles.isEmpty() || !roles.get(0).equals(principal.role())
                || !new LinkedHashSet<>(sysRolePermMapper.findPermCodesByRoleCodes(roles)).equals(principal.permissions())) {
            throw new io.jsonwebtoken.JwtException("账号权限已变更，请重新登录");
        }
    }

    /**
     * 查询当前登录人（从 JWT 上下文读取，不查库）。
     *
     * <p>用于前端刷新页面后重建登录态。
     *
     * @throws BizException UNAUTHORIZED 未登录时
     */
    @Transactional(readOnly = true)
    public CurrentUserResponse me() {
        CurrentUser user = CurrentUserHolder.get()
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED));
        return CurrentUserResponse.from(user);
    }
}
