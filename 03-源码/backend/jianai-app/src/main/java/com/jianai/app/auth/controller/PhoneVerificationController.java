package com.jianai.app.auth.controller;

import com.jianai.app.auth.application.PhoneVerificationService;
import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.Result;
import com.jianai.common.security.CurrentUserHolder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class PhoneVerificationController {
    private final PhoneVerificationService verification;

    @PostMapping("/phone-code")
    public Result<PhoneVerificationService.Delivery> request(@Valid @RequestBody PhoneVerificationService.Send request) {
        if (request.purpose()==PhoneVerificationService.Purpose.VERIFY)
            throw new BizException(ErrorCode.FORBIDDEN);
        return Result.ok(verification.request(request,null));
    }

    @PostMapping("/phone-verification/code")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<PhoneVerificationService.Delivery> verificationCode(@Valid @RequestBody PhoneVerificationService.Send request) {
        return Result.ok(verification.request(new PhoneVerificationService.Send(PhoneVerificationService.Purpose.VERIFY,request.phone()),
                CurrentUserHolder.getOrAnonymous().userId()));
    }

    @GetMapping("/phone-verification")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<Boolean> status() { return Result.ok(verification.isVerified(CurrentUserHolder.getOrAnonymous().userId())); }

    @PostMapping("/phone-verification")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<Void> verify(@Valid @RequestBody PhoneVerificationService.Proof proof) {
        verification.verify(proof,CurrentUserHolder.getOrAnonymous().userId());
        return Result.ok();
    }

    @PostMapping("/password-reset")
    public Result<Void> reset(@Valid @RequestBody PhoneVerificationService.Reset request) {
        verification.reset(request);
        return Result.ok();
    }

    @GetMapping("/demo-inbox/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PhoneVerificationService.DemoMessage> demo(@PathVariable String id) {
        return Result.ok(verification.demoMessage(id));
    }
}
