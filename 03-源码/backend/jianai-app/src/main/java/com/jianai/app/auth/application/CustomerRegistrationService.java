package com.jianai.app.auth.application;

import com.jianai.app.auth.dto.LoginRequest;
import com.jianai.app.auth.dto.LoginResponse;
import com.jianai.app.auth.dto.RegisterRequest;
import com.jianai.app.infrastructure.persistence.SysUserMapper;
import com.jianai.app.infrastructure.persistence.SysUserPO;
import com.jianai.app.infrastructure.persistence.SysUserRoleMapper;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.member.application.MemberApplicationService;
import com.jianai.member.dto.CreateMemberRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** 同事务创建会员档案、账户、登录账号和顾客角色。 */
@Service
@RequiredArgsConstructor
public class CustomerRegistrationService {
    private final SysUserMapper users;
    private final SysUserRoleMapper roles;
    private final MemberApplicationService members;
    private final PasswordEncoder passwords;
    private final AuthApplicationService authentication;
    private final PlatformTransactionManager transactions;
    private final PhoneVerificationService verification;

    public LoginResponse register(RegisterRequest request) {
        return register(request, false);
    }

    public LoginResponse registerVerified(RegisterRequest request, PhoneVerificationService.Proof proof) {
        if (!request.phone().equals(proof.phone())) throw new BizException(ErrorCode.BAD_REQUEST,"注册手机号须与验证手机号一致");
        verification.consumeRegistration(proof);
        return register(request,true);
    }

    private LoginResponse register(RegisterRequest request,boolean verified) {
        TransactionTemplate transaction = new TransactionTemplate(transactions);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return transaction.execute(status -> registerWithinTransaction(request,verified));
            } catch (PessimisticLockingFailureException exception) {
                // 会员编号并发写入发生死锁时，先完整回滚，再从新事务重试。
            }
        }
        throw new BizException(ErrorCode.CONFLICT, "注册请求繁忙，请重试");
    }

    private LoginResponse registerWithinTransaction(RegisterRequest request,boolean verified) {
        if (users.findByUsername(request.username()) != null) {
            throw usernameTaken();
        }

        CreateMemberRequest profile = new CreateMemberRequest();
        profile.setPhone(request.phone());
        Long memberId = members.create(profile).getId();

        SysUserPO user = new SysUserPO();
        user.setUsername(request.username());
        user.setNickname(request.username());
        user.setPasswordHash(passwords.encode(request.password()));
        user.setMemberId(memberId);
        user.setStatus(1);
        user.setDeleted(0);
        user.setVersion(0);
        try {
            users.insert(user);
        } catch (DuplicateKeyException exception) {
            // 并发抢同一用户名时，外层事务回滚本次新建的会员和账户。
            throw usernameTaken();
        }
        if (roles.assignCustomerRole(user.getId()) != 1) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "顾客角色配置缺失，请联系管理员");
        }
        if (verified) verification.markVerified(user.getId());
        return authentication.login(new LoginRequest(request.username(), request.password()));
    }

    private BizException usernameTaken() {
        return new BizException(ErrorCode.CONFLICT, "用户名已被使用，请更换用户名");
    }
}
