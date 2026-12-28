package com.jianai.store.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

/**
 * 修改门店请求。
 *
 * <p><b>刻意不含 code 字段：</b>门店编码是唯一标识，创建后不允许修改 ——
 * 它可能已被外部系统（预约短信、对账文件）引用。要改编码只能停业旧门店、
 * 建新门店，这是业务决策而非技术限制。
 */
public class UpdateStoreRequest {

    @NotBlank(message = "门店名称不能为空")
    @Size(max = 64, message = "门店名称最长 64 字符")
    private String name;

    @NotBlank(message = "门店地址不能为空")
    @Size(max = 255, message = "门店地址最长 255 字符")
    private String address;

    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系电话需为 11 位手机号")
    private String phone;

    @NotNull(message = "开门时间不能为空")
    private LocalTime openTime;

    @NotNull(message = "关门时间不能为空")
    private LocalTime closeTime;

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
