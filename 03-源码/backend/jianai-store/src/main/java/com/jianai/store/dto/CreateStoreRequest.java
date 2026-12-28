package com.jianai.store.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

/**
 * 创建门店请求。
 *
 * <p><b>校验为什么放 DTO 而不是领域对象：</b>
 * jakarta.validation 是框架注解，放进 domain 会违反 R2（domain 禁框架）。
 * 输入格式校验属于「边界关注点」，用 DTO 承载最干净；
 * 而**业务不变量**（如营业时间必须合法）仍在领域对象里校验。两者不重复。
 */
public class CreateStoreRequest {

    /** 门店编码，全局唯一 */
    @NotBlank(message = "门店编码不能为空")
    @Size(max = 32, message = "门店编码最长 32 字符")
    private String code;

    @NotBlank(message = "门店名称不能为空")
    @Size(max = 64, message = "门店名称最长 64 字符")
    private String name;

    @NotBlank(message = "门店地址不能为空")
    @Size(max = 255, message = "门店地址最长 255 字符")
    private String address;

    /** 联系电话（手机号） */
    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系电话需为 11 位手机号")
    private String phone;

    /** 开门时间，格式 HH:mm */
    @NotNull(message = "开门时间不能为空")
    private LocalTime openTime;

    /** 关门时间，格式 HH:mm。允许小于开门时间，表示跨午夜营业 */
    @NotNull(message = "关门时间不能为空")
    private LocalTime closeTime;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public void setOpenTime(LocalTime openTime) {
        this.openTime = openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(LocalTime closeTime) {
        this.closeTime = closeTime;
    }
}
