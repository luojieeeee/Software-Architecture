package com.jianai.member.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 会员建档请求（FR-10，管理员/店长为顾客开卡）。
 *
 * <p><b>只收明文手机号：</b>脱敏与哈希由服务端在聚合根内完成
 * （{@code Member.create}），绝不相信前端传来的 masked/hash 值。
 */
public class CreateMemberRequest {

    /** 明文手机号（11 位） */
    @NotBlank(message = "手机号不能为空")
    private String phone;

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
