package com.jianai.barber.dto;

import com.jianai.barber.domain.BarberLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 创建技师请求。
 */
public class CreateBarberRequest {

    @NotNull(message = "所属门店不能为空")
    private Long storeId;

    @NotBlank(message = "技师姓名不能为空")
    @Size(max = 32, message = "技师姓名最长 32 字符")
    private String name;

    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系电话需为 11 位手机号")
    private String phone;

    /** 职级，不传默认「技师」 */
    private BarberLevel level;

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public BarberLevel getLevel() {
        return level;
    }

    public void setLevel(BarberLevel level) {
        this.level = level;
    }
}
