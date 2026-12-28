package com.jianai.common.event;

public record MemberNotice(Long memberId, String key, String title, String body, String target) {
    public static MemberNotice order(Long memberId, String key, String title, String body) {
        return new MemberNotice(memberId, key, title, body, "orders");
    }
}
