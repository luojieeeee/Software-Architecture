package com.jianai.member.domain;

import java.time.LocalDateTime;

/** 会员编号及脱敏后的联系方式，对应 t_mbr_member。 */
public record MemberProfile(Long id, String memberNo, String phoneMasked, String phoneHash,
                            LocalDateTime createdAt) {
}
