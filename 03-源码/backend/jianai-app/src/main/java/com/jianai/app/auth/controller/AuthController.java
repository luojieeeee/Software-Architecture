package com.jianai.app.auth.controller;

import com.jianai.app.auth.application.AuthApplicationService;
import com.jianai.app.auth.application.CustomerRegistrationService;
import com.jianai.app.auth.dto.CurrentUserResponse;
import com.jianai.app.auth.dto.LoginRequest;
import com.jianai.app.auth.dto.LoginResponse;
import com.jianai.app.auth.dto.RegisterRequest;
import com.jianai.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。
 *
 * <p>{@code /api/v1/auth/**} 整体放行登录（否则没有 Token 就登录不了），
 * 但 {@code /me} 需要已登录 —— 这个区分在 {@code SecurityConfig} 的
 * 授权规则里声明。
 */
@Tag(name = "认证鉴权", description = "登录签发 JWT / 查询当前登录人")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthApplicationService authApplicationService;
    private final CustomerRegistrationService customerRegistrationService;

    @Operation(summary = "顾客注册", description = "创建普通会员及顾客账号，成功后签发登录凭证")
    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        throw new com.jianai.common.exception.BizException(com.jianai.common.exception.ErrorCode.BAD_REQUEST,"请通过新版注册页面验证手机号");
    }

    public record VerifiedRegistration(@jakarta.validation.constraints.NotNull @Valid RegisterRequest registration,
            @jakarta.validation.constraints.NotNull @Valid com.jianai.app.auth.application.PhoneVerificationService.Proof proof) {}

    @PostMapping("/register-verified")
    public Result<LoginResponse> registerVerified(@Valid @RequestBody VerifiedRegistration request) {
        return Result.ok(customerRegistrationService.registerVerified(request.registration(),request.proof()));
    }

    @Operation(summary = "登录", description = "校验账号密码，签发 JWT。演示账号见 V3 种子数据")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authApplicationService.login(request));
    }

    @Operation(summary = "当前登录人", description = "JWT 经账号状态与权限复核后重建当前登录态")
    @GetMapping("/me")
    public Result<CurrentUserResponse> me() {
        return Result.ok(authApplicationService.me());
    }
}
