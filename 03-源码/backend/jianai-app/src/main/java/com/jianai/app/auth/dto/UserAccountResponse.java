package com.jianai.app.auth.dto;

public record UserAccountResponse(Long id, String username, String nickname, Integer status, Long storeId) { }
