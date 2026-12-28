package com.jianai.common.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 当前登录人（从 JWT 解析出的安全上下文）。
 *
 * <p>字段与 ADR-006 约定的 JWT payload 一致：{@code userId}、{@code role}、
 * {@code storeId}（店长/技师为所属门店，admin/customer 为 null）、权限码列表。
 *
 * <p><b>为什么 storeId 要进 Token：</b>数据级过滤需要知道「我是哪个门店的」，
 * 若每次查库获取，既多一次往返，也让过滤逻辑分散。放进 Token 后
 * 任意业务模块都能直接读取，无需反向依赖认证模块。
 *
 * @param userId      用户主键
 * @param username    登录名
 * @param role        角色编码（{@link RoleCode#name()}）
 * @param storeId     所属门店；admin / customer 为 null
 * @param barberId    关联技师档案 ID；仅技师账号携带
 * @param memberId    关联会员档案 ID；仅顾客账号携带
 * @param permissions 权限码集合，不可变
 */
public record CurrentUser(Long userId, String username, String role, Long storeId,
                          Long barberId, Long memberId, Set<String> permissions, Integer credentialVersion) {

    public CurrentUser(Long userId, String username, String role, Long storeId,
                       Long barberId, Long memberId, Set<String> permissions) {
        this(userId, username, role, storeId, barberId, memberId, permissions, 0);
    }

    /** 兼容不需要档案映射的调用方（如管理员、单元测试） */
    public CurrentUser(Long userId, String username, String role, Long storeId,
                       Set<String> permissions) {
        this(userId, username, role, storeId, null, null, permissions);
    }

    public CurrentUser {
        permissions = permissions == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(permissions));
    }

    /** 是否持有指定权限码（@PreAuthorize 之外的程序化校验） */
    public boolean hasPermission(String permCode) {
        return permCode != null && permissions.contains(permCode);
    }

    /** 数据范围：全域 / 本店 / 本人 */
    public DataScope dataScope() {
        RoleCode code = RoleCode.fromCode(role);
        return code == null ? DataScope.SELF : code.getDataScope();
    }

    public boolean isAdmin() {
        return RoleCode.ADMIN.name().equals(role);
    }

    /** 是否被限制在本店数据内（店长）—— 数据级过滤的核心判断 */
    public boolean isStoreScoped() {
        return dataScope() == DataScope.STORE;
    }

    /** 是否只能看本人数据（技师 / 顾客） */
    public boolean isSelfScoped() {
        return dataScope() == DataScope.SELF;
    }

    /** 匿名上下文（未登录或 Token 解析失败时使用） */
    public static CurrentUser anonymous() {
        return new CurrentUser(null, null, null, null, Set.of());
    }
}
