package com.jianai.app.auth;

import com.jianai.app.auth.application.AuthApplicationService;
import com.jianai.app.auth.application.CustomerRegistrationService;
import com.jianai.app.auth.dto.LoginRequest;
import com.jianai.app.auth.dto.LoginResponse;
import com.jianai.app.auth.dto.RegisterRequest;
import com.jianai.app.infrastructure.persistence.SysUserMapper;
import com.jianai.app.infrastructure.persistence.SysUserPO;
import com.jianai.app.infrastructure.persistence.SysUserRoleMapper;
import com.jianai.common.exception.BizException;
import com.jianai.common.security.CurrentUser;
import com.jianai.member.application.MemberApplicationService;
import com.jianai.member.dto.CreateMemberRequest;
import com.jianai.member.dto.MemberResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CustomerRegistrationServiceTest {
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final SysUserRoleMapper roles = mock(SysUserRoleMapper.class);
    private final MemberApplicationService members = mock(MemberApplicationService.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final AuthApplicationService authentication = mock(AuthApplicationService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final CustomerRegistrationService service = new CustomerRegistrationService(
            users, roles, members, passwords, authentication, transactions, mock(com.jianai.app.auth.application.PhoneVerificationService.class));
    private final RegisterRequest request = new RegisterRequest(
            "new_customer", "13912345678", "customer123", "customer123");

    @BeforeEach
    void setup() {
        when(transactions.getTransaction(any())).thenAnswer(invocation -> mock(TransactionStatus.class));
        MemberResponse member = mock(MemberResponse.class);
        when(member.getId()).thenReturn(77L);
        when(members.create(any())).thenReturn(member);
        when(passwords.encode("customer123")).thenReturn("encoded-password");
        when(users.insert(any(SysUserPO.class))).thenAnswer(invocation -> {
            invocation.<SysUserPO>getArgument(0).setId(88L);
            return 1;
        });
        when(roles.assignCustomerRole(88L)).thenReturn(1);
    }

    @Test
    void createsBoundCustomerAndUsesExistingLoginFlow() {
        LoginResponse expected = LoginResponse.of("test-token", 3600,
                new CurrentUser(88L, "new_customer", "CUSTOMER", null, null, 77L, Set.of("member:read")));
        when(authentication.login(new LoginRequest("new_customer", "customer123"))).thenReturn(expected);

        assertSame(expected, service.register(request));

        ArgumentCaptor<SysUserPO> account = ArgumentCaptor.forClass(SysUserPO.class);
        verify(users).insert(account.capture());
        assertEquals("new_customer", account.getValue().getUsername());
        assertEquals("encoded-password", account.getValue().getPasswordHash());
        assertEquals(77L, account.getValue().getMemberId());
        assertTrue(account.getValue().isEnabled());
        assertNull(account.getValue().getStoreId());
        assertNull(account.getValue().getBarberId());
        ArgumentCaptor<CreateMemberRequest> profile = ArgumentCaptor.forClass(CreateMemberRequest.class);
        verify(members).create(profile.capture());
        assertEquals("13912345678", profile.getValue().getPhone());
        verify(roles).assignCustomerRole(88L);
    }

    @Test
    void duplicateUsernameStopsBeforeMemberCreation() {
        when(users.findByUsername("new_customer")).thenReturn(new SysUserPO());
        assertEquals(409, assertThrows(BizException.class, () -> service.register(request)).getCode());
        verifyNoInteractions(members, passwords, authentication);
        verify(users, never()).insert(any(SysUserPO.class));
    }

    @Test
    void concurrentUsernameConflictBecomesBusinessError() {
        when(users.insert(any(SysUserPO.class))).thenThrow(new DuplicateKeyException("duplicate username"));
        assertEquals(409, assertThrows(BizException.class, () -> service.register(request)).getCode());
        verifyNoInteractions(roles, authentication);
    }

    @Test
    void existingPhoneCannotClaimAnExistingMember() {
        when(members.create(any())).thenThrow(new BizException(2003, "该手机号已注册"));
        assertEquals(2003, assertThrows(BizException.class, () -> service.register(request)).getCode());
        verify(users, never()).insert(any(SysUserPO.class));
        verifyNoInteractions(roles, passwords, authentication);
    }

    @Test
    void missingCustomerRoleAbortsRegistration() {
        when(roles.assignCustomerRole(88L)).thenReturn(0);
        assertEquals(500, assertThrows(BizException.class, () -> service.register(request)).getCode());
        verifyNoInteractions(authentication);
    }

    @Test
    void deadlockRollsBackAndStartsFreshTransactionBeforeRetry() {
        when(users.insert(any(SysUserPO.class)))
                .thenThrow(new PessimisticLockingFailureException("deadlock"))
                .thenAnswer(invocation -> {
                    invocation.<SysUserPO>getArgument(0).setId(88L);
                    return 1;
                });

        service.register(request);

        verify(transactions, times(2)).getTransaction(any());
        verify(transactions).rollback(any());
        verify(transactions).commit(any());
        verify(authentication).login(new LoginRequest("new_customer", "customer123"));
    }

    @Test
    void repeatedLockFailuresLeaveARecoverableRegistrationConflict() {
        when(users.insert(any(SysUserPO.class)))
                .thenThrow(new PessimisticLockingFailureException("deadlock"));

        assertEquals(409, assertThrows(BizException.class, () -> service.register(request)).getCode());

        verify(transactions, times(3)).rollback(any());
        verify(transactions, never()).commit(any());
        verifyNoInteractions(authentication);
    }
}
