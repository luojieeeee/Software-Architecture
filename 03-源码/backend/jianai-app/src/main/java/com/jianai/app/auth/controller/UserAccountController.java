package com.jianai.app.auth.controller;

import com.jianai.app.auth.application.UserAccountApplicationService;
import com.jianai.app.auth.dto.UserAccountResponse;
import com.jianai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserAccountController {
    private final UserAccountApplicationService accounts;
    @GetMapping public Result<List<UserAccountResponse>> list() { return Result.ok(accounts.list()); }
    @PostMapping("/{id}/status") public Result<Void> status(@PathVariable Long id, @RequestParam int status) {
        accounts.changeStatus(id,status);
        return Result.ok();
    }
}
