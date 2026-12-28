package com.jianai.member.domain;

import java.util.List;

/**
 * 会员分页切片（与 appointment 模块的 AppointmentSlice 同构）。
 *
 * @param total   总记录数
 * @param content 当前页内容
 */
public record MemberSlice(long total, List<Member> content) {
}
