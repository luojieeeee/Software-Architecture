package com.jianai.common.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 安全上下文（当前登录人）测试。
 *
 * <p>重点是<b>数据范围的推导</b> —— NFR-07「店长越权访问拦截率 100%」
 * 最终落到 {@link CurrentUser#isStoreScoped()} 这一个判断上，
 * 它错了整条数据级过滤就会失效。
 */
class CurrentUserTest {

    private CurrentUser user(String role, Long storeId, String... perms) {
        return new CurrentUser(1L, "tester", role, storeId, Set.of(perms));
    }

    @Test
    @DisplayName("各角色数据范围推导正确")
    void shouldDeriveDataScopeFromRole() {
        assertEquals(DataScope.ALL, user("ADMIN", null).dataScope());
        assertEquals(DataScope.STORE, user("MANAGER", 1L).dataScope());
        assertEquals(DataScope.SELF, user("BARBER", 2L).dataScope());
        assertEquals(DataScope.SELF, user("CUSTOMER", null).dataScope());
    }

    @Test
    @DisplayName("未知角色按最保守的 SELF 处理（失败方向安全）")
    void shouldFallbackToMostRestrictiveScope() {
        CurrentUser unknown = user("HACKER", null);
        assertEquals(DataScope.SELF, unknown.dataScope(),
                "无法识别的角色必须按最小权限处理，否则等于放开");
    }

    @Test
    @DisplayName("isStoreScoped 仅店长为 true")
    void shouldFlagStoreScopedOnlyForManager() {
        assertTrue(user("MANAGER", 1L).isStoreScoped());
        assertFalse(user("ADMIN", null).isStoreScoped());
        assertFalse(user("BARBER", 1L).isStoreScoped());
        assertFalse(user("CUSTOMER", null).isStoreScoped());
    }

    @Test
    @DisplayName("权限码判断：持有则为 true，未持有/入参为 null 为 false")
    void shouldCheckPermission() {
        CurrentUser u = user("MANAGER", 1L, "appointment:confirm", "store:manage");

        assertTrue(u.hasPermission("appointment:confirm"));
        assertFalse(u.hasPermission("appointment:create"));
        assertFalse(u.hasPermission(null));
    }

    @Test
    @DisplayName("权限集合不可变，防止调用方意外修改安全上下文")
    void shouldBeImmutable() {
        CurrentUser u = user("ADMIN", null, "report:read");

        assertThrows(UnsupportedOperationException.class,
                () -> u.permissions().add("appointment:confirm"));
    }

    @Test
    @DisplayName("权限为 null 时兜底为空集合而非 NPE")
    void shouldHandleNullPermissions() {
        CurrentUser u = new CurrentUser(1L, "tester", "ADMIN", null, null);

        assertNotNull(u.permissions());
        assertTrue(u.permissions().isEmpty());
        assertFalse(u.hasPermission("anything"));
    }

    @Test
    @DisplayName("匿名上下文无任何权限")
    void shouldHaveNoPermissionWhenAnonymous() {
        CurrentUser anonymous = CurrentUser.anonymous();

        assertNull(anonymous.userId());
        assertFalse(anonymous.hasPermission("appointment:read"));
        assertEquals(DataScope.SELF, anonymous.dataScope());
    }

    @Test
    @DisplayName("RoleCode.fromCode 大小写不敏感，非法值返回 null")
    void shouldParseRoleCode() {
        assertEquals(RoleCode.ADMIN, RoleCode.fromCode("admin"));
        assertEquals(RoleCode.MANAGER, RoleCode.fromCode(" Manager "));
        assertNull(RoleCode.fromCode("not-a-role"));
        assertNull(RoleCode.fromCode(null));
    }

    @Test
    @DisplayName("DataScope.fromCode 无法识别时按 SELF 处理")
    void shouldParseDataScope() {
        assertEquals(DataScope.ALL, DataScope.fromCode("all"));
        assertEquals(DataScope.STORE, DataScope.fromCode("STORE"));
        assertEquals(DataScope.SELF, DataScope.fromCode("garbage"));
        assertEquals(DataScope.SELF, DataScope.fromCode(null));
    }

    @Test
    @DisplayName("角色编码共 4 类，与 03-逻辑架构视图 的角色划分一致")
    void shouldHaveExactlyFourRoles() {
        List<String> codes = java.util.Arrays.stream(RoleCode.values())
                .map(RoleCode::name)
                .sorted()
                .toList();
        assertEquals(List.of("ADMIN", "BARBER", "CUSTOMER", "MANAGER"), codes);
    }
}
