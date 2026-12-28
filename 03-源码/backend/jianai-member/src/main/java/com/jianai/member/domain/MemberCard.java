package com.jianai.member.domain;

import lombok.Data;
import java.time.LocalDateTime;

/** 首次储值成功后建立的会员卡，余额用尽仍保留办卡身份。 */
@Data
public class MemberCard {
    private Long memberId;
    private String sourceBizNo;
    private LocalDateTime openedAt;
}
