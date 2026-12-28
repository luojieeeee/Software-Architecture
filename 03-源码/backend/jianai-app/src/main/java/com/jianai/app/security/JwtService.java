package com.jianai.app.security;

import com.jianai.common.security.CurrentUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * JWT 签发与解析（ADR-006 的凭证载体）。
 *
 * <p><b>payload 约定</b>（与 03-逻辑架构视图.md §3.3.4 一致）：
 * <pre>
 *   sub      用户 ID
 *   username 登录名
 *   role     角色编码（ADMIN / MANAGER / BARBER / CUSTOMER）
 *   storeId  所属门店；admin / customer 不携带该 claim
 *   perms    权限码列表
 * </pre>
 *
 * <p><b>为什么 storeId 要进 Token：</b>数据级过滤需要知道「我是哪个门店的」。
 * 放进 Token 后任意业务模块都能从 {@link CurrentUser} 直接读取，
 * 不必每次查库，也不必反向依赖认证模块。
 *
 * <p>credentialVersion 绑定用户版本，JwtAuthenticationFilter 调用认证服务复核账户状态和权限。
 */
@Component
public class JwtService {

    /** HMAC-SHA256 要求密钥至少 256 bit（32 字节） */
    private static final int MIN_KEY_BYTES = 32;

    private final SecretKey signingKey;
    private final Duration expiration;

    public JwtService(@Value("${jianai.jwt.secret}") String secret,
                      @Value("${jianai.jwt.expiration:30m}") Duration expiration) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException(
                    "jianai.jwt.secret 长度不足：HS256 要求至少 " + MIN_KEY_BYTES
                            + " 字节，当前 " + keyBytes.length
                            + "。请通过环境变量 JIANAI_JWT_SECRET 注入更强的密钥");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expiration = expiration;
    }

    /** 签发 Token */
    public String issue(CurrentUser user) {
        Instant now = Instant.now();
        io.jsonwebtoken.JwtBuilder builder = Jwts.builder()
                .subject(String.valueOf(user.userId()))
                .claim("credentialVersion", user.credentialVersion())
                .claim("username", user.username())
                .claim("role", user.role())
                .claim("perms", new ArrayList<>(user.permissions()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiration)));
        // storeId 为 null 时不写入 claim（JJWT 不接受 null claim 值）
        if (user.storeId() != null) {
            builder.claim("storeId", user.storeId());
        }
        if (user.barberId() != null) {
            builder.claim("barberId", user.barberId());
        }
        if (user.memberId() != null) {
            builder.claim("memberId", user.memberId());
        }
        return builder.signWith(signingKey).compact();
    }

    /**
     * 解析 Token。
     *
     * @throws io.jsonwebtoken.JwtException 签名不符 / 已过期 / 格式错误
     */
    public CurrentUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Long userId = Long.valueOf(claims.getSubject());
        String username = claims.get("username", String.class);
        String role = claims.get("role", String.class);
        Long storeId = readLong(claims.get("storeId"));
        Long barberId = readLong(claims.get("barberId"));
        Long memberId = readLong(claims.get("memberId"));
        List<String> perms = readPerms(claims.get("perms"));

        return new CurrentUser(userId, username, role, storeId, barberId, memberId,
                perms.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(perms),
                claims.get("credentialVersion", Integer.class));
    }

    /** Token 有效期（供登录接口告诉前端何时该刷新） */
    public Duration getExpiration() {
        return expiration;
    }

    // ==================== 私有 ====================

    /** claim 中的数字可能被反序列化为 Integer 或 Long，统一转 Long */
    private Long readLong(Object raw) {
        if (raw instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private List<String> readPerms(Object raw) {
        if (raw instanceof List<?> list) {
            List<String> perms = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item instanceof String s) {
                    perms.add(s);
                }
            }
            return perms;
        }
        return List.of();
    }
}
