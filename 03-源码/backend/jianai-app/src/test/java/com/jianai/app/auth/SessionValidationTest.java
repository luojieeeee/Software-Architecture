package com.jianai.app.auth;

import com.jianai.app.auth.application.AuthApplicationService;
import com.jianai.app.infrastructure.persistence.*;
import com.jianai.app.security.JwtService;
import com.jianai.common.security.CurrentUser;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionValidationTest {
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final SysUserRoleMapper roles = mock(SysUserRoleMapper.class);
    private final SysRolePermMapper permissions = mock(SysRolePermMapper.class);
    private final AuthApplicationService service = new AuthApplicationService(users,roles,permissions,mock(PasswordEncoder.class),mock(JwtService.class));
    private final CurrentUser principal = new CurrentUser(1L,"user","CUSTOMER",null,null,2L,Set.of("member:read"),3);
    private SysUserPO user;
    @BeforeEach void setup() {
        user = new SysUserPO(); user.setId(1L); user.setUsername("user"); user.setMemberId(2L); user.setVersion(3); user.setStatus(1);
        when(users.findSessionUser(1L)).thenReturn(user);
        when(roles.findRoleCodesByUserId(1L)).thenReturn(List.of("CUSTOMER"));
        when(permissions.findPermCodesByRoleCodes(List.of("CUSTOMER"))).thenReturn(List.of("member:read"));
    }
    @Test void currentAccountIsAccepted() { assertDoesNotThrow(() -> service.validateSession(principal)); }
    @Test void disabledAccountIsRejected() { user.setStatus(0); assertThrows(JwtException.class, () -> service.validateSession(principal)); }
    @Test void oldTokenRemainsInvalidAfterReenable() { user.setVersion(5); assertThrows(JwtException.class, () -> service.validateSession(principal)); }
    @Test void changedPermissionsInvalidateToken() {
        when(permissions.findPermCodesByRoleCodes(List.of("CUSTOMER"))).thenReturn(List.of());
        assertThrows(JwtException.class, () -> service.validateSession(principal));
    }
    @Test void changedProfileBindingInvalidatesToken() { user.setMemberId(9L); assertThrows(JwtException.class, () -> service.validateSession(principal)); }
    @Test void deletedAccountInvalidatesToken() { when(users.findSessionUser(1L)).thenReturn(null); assertThrows(JwtException.class, () -> service.validateSession(principal)); }
}
