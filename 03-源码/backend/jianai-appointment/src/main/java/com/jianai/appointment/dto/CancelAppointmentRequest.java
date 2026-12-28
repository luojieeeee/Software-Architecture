package com.jianai.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 取消预约请求。
 *
 * <p><b>为什么 reason 走请求体而非 @RequestParam：</b>
 * 取消原因常含中文。若放在 URL 查询串里，客户端未做百分号编码时，
 * Tomcat 会按 RFC 7230 拒绝非 ASCII 字符（返回 400）。
 * 放到 JSON 请求体里由消息体读取，天然支持 UTF-8，规避此问题。
 *
 * <p>同时，取消是「带语义的状态迁移」而非简单删除，本就是写操作，
 * 用 POST + body 比 GET/POST + query 更符合 REST 语义。
 */
@Data
public class CancelAppointmentRequest {

    /** 取消原因（必填，领域层会拒绝空白值） */
    @NotBlank(message = "取消原因不能为空")
    private String reason;
}
