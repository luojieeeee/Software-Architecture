package com.jianai.app.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 顾客自助注册，账号角色和会员身份由服务端设置。 */
public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        @Pattern(regexp = "[A-Za-z0-9_]{4,32}", message = "用户名须为 4–32 位字母、数字或下划线")
        String username,

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "1[3-9][0-9]{9}", message = "请输入有效的 11 位手机号")
        String phone,

        @NotBlank(message = "密码不能为空")
        @Pattern(regexp = "[\\x21-\\x7E]{8,64}", message = "密码须为 8–64 位字母、数字或英文符号")
        String password,

        @NotBlank(message = "请再次输入密码")
        String confirmPassword
) {
    public RegisterRequest {
        username = username == null ? null : username.trim();
        phone = phone == null ? null : phone.trim();
    }

    @AssertTrue(message = "两次输入的密码不一致")
    public boolean isPasswordMatching() {
        return password != null && password.equals(confirmPassword);
    }
}
