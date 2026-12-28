package com.jianai.member.domain;

import com.jianai.common.domain.Money;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 会员档案和账户状态的读取模型。 */
public class Member {

    private MemberProfile profile;
    private final MemberAccount account;

    private Member(MemberProfile profile, MemberAccount account) {
        this.profile = profile;
        this.account = account;
    }

    /**
     * 建档（管理员/店长为顾客开设会员）。
     *
     * @param memberNo 会员编号（应用层生成）
     * @param phone    明文手机号（仅此方法接触明文，随即脱敏 + 哈希）
     */
    public static Member create(String memberNo, String phone) {
        MemberProfile profile = new MemberProfile(null, requireText(memberNo, "会员编号"),
                maskPhone(phone), hashPhone(phone), null);
        MemberAccount account = new MemberAccount(null, MemberLevel.NORMAL, Money.zero(), 0,
                Money.zero(), MemberStatus.ACTIVE, 0, null);
        return new Member(profile, account);
    }

    /** 从持久化状态还原（供基础设施层装配） */
    public static Member restore(Long id, String memberNo, String phoneMasked, String phoneHash,
                                 MemberLevel level, Money balance, int points, Money totalSpend,
                                 MemberStatus status, int version,
                                 LocalDateTime createdAt, LocalDateTime updatedAt) {
        MemberProfile profile = new MemberProfile(id, memberNo, phoneMasked, phoneHash, createdAt);
        MemberAccount account = new MemberAccount(id, level, balance, points, totalSpend, status, version, updatedAt);
        return new Member(profile, account);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "不能为空");
        }
        return value.trim();
    }

    /** 13812345678 → 138****5678 */
    static String maskPhone(String phone) {
        String digits = normalizePhone(phone);
        if (digits.length() != 11) {
            throw new IllegalArgumentException("手机号必须为 11 位");
        }
        return digits.substring(0, 3) + "****" + digits.substring(7);
    }

    /** 手机号 SHA-256 十六进制（检索键；不明文落库） */
    static String hashPhone(String phone) {
        String digits = normalizePhone(phone);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(digits.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 是 JDK 强制算法，正常不会发生
            throw new IllegalStateException("SHA-256 算法不可用", e);
        }
    }

    private static String normalizePhone(String phone) {
        if (phone == null) {
            throw new IllegalArgumentException("手机号不能为空");
        }
        String digits = phone.trim();
        if (!digits.matches("\\d{11}")) {
            throw new IllegalArgumentException("手机号必须为 11 位数字");
        }
        return digits;
    }


    public Long getId() {
        return profile.id();
    }

    public String getMemberNo() {
        return profile.memberNo();
    }

    public String getPhoneMasked() {
        return profile.phoneMasked();
    }

    public String getPhoneHash() {
        return profile.phoneHash();
    }

    public LocalDateTime getCreatedAt() {
        return profile.createdAt();
    }

    public MemberAccount getAccount() {
        return account;
    }

    /** 由基础设施层在 insert 后回填自增 ID */
    public void assignId(Long id) {
        profile = new MemberProfile(id, profile.memberNo(), profile.phoneMasked(), profile.phoneHash(), profile.createdAt());
        account.assignMemberId(id);
    }

    /** 会员编号中的日期部分（生成器按日取最大序号用） */
    public static String datePart(LocalDate date) {
        return String.format("%04d%02d%02d", date.getYear(), date.getMonthValue(), date.getDayOfMonth());
    }
}
