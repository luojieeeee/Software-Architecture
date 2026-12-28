package com.jianai.app.security;

import com.jianai.common.security.CurrentUser;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 签发与解析测试。
 *
 * <p>重点验证：<b>Token 里的信息必须能原样读回</b>。
 * 若解析时丢失 storeId 或权限码，数据级过滤与接口级鉴权会静默失效
 * —— 那种故障在集成测试里很难定位，因此在此钉死。
 */
class JwtServiceTest {

    /** 32 字节以上，满足 HS256 最低要求 */
    private static final String SECRET = "jianai-jwt-test-secret-key-32bytes-min";

    private final JwtService jwtService = new JwtService(SECRET, Duration.ofMinutes(30));

    private CurrentUser sampleUser(Long storeId) {
        return new CurrentUser(42L, "manager01", "MANAGER", storeId,
                new LinkedHashSet<>(List.of("appointment:read", "appointment:confirm")));
    }

    @Test
    @DisplayName("签发后解析应原样还原全部字段")
    void shouldRoundTripAllFields() {
        CurrentUser user = sampleUser(1L);
        String token = jwtService.issue(user);

        CurrentUser parsed = jwtService.parse(token);

        assertEquals(42L, parsed.userId());
        assertEquals("manager01", parsed.username());
        assertEquals("MANAGER", parsed.role());
        assertEquals(1L, parsed.storeId());
        assertEquals(user.permissions(), parsed.permissions());
    }

    @Test
    @DisplayName("storeId 为 null 时不写 claim，解析结果为 null（不抛异常）")
    void shouldOmitNullStoreId() {
        // admin / customer 不归属门店，Token 中不应出现 storeId
        CurrentUser admin = new CurrentUser(1L, "admin", "ADMIN", null,
                new LinkedHashSet<>(List.of("report:read")));
        String token = jwtService.issue(admin);

        CurrentUser parsed = jwtService.parse(token);

        assertNull(parsed.storeId(), "admin 的 Token 不应携带 storeId");
        assertEquals("ADMIN", parsed.role());
        assertEquals(admin.permissions(), parsed.permissions());
    }

    @Test
    @DisplayName("权限码顺序与内容保持稳定（Token 内容确定）")
    void shouldKeepPermissionOrder() {
        CurrentUser user = sampleUser(2L);
        String token = jwtService.issue(user);

        assertTrue(token.split("\\.").length == 3, "JWT 应为 header.payload.signature 三段");
        assertEquals(List.of("appointment:read", "appointment:confirm"),
                List.copyOf(jwtService.parse(token).permissions()));
    }

    @Test
    @DisplayName("过期 Token 解析抛 JwtException")
    void shouldRejectExpiredToken() {
        JwtService shortLived = new JwtService(SECRET, Duration.ofSeconds(-10));
        String token = shortLived.issue(sampleUser(1L));

        assertThrows(JwtException.class, () -> jwtService.parse(token));
    }

    @Test
    @DisplayName("签名被篡改的 Token 解析抛 JwtException")
    void shouldRejectTamperedToken() {
        String token = jwtService.issue(sampleUser(1L));
        // 改动 payload 第一段内容，签名随之失效
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThrows(JwtException.class, () -> jwtService.parse(tampered));
    }

    @Test
    @DisplayName("用另一个密钥签发的 Token 无法通过校验")
    void shouldRejectTokenFromOtherSecret() {
        JwtService attacker = new JwtService("another-secret-key-with-32-bytes-min!!",
                Duration.ofMinutes(30));
        String foreignToken = attacker.issue(sampleUser(1L));

        assertThrows(JwtException.class, () -> jwtService.parse(foreignToken));
    }

    @Test
    @DisplayName("密钥不足 32 字节时启动即失败（而非首次登录才报错）")
    void shouldRejectWeakSecretAtStartup() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new JwtService("too-short", Duration.ofMinutes(30)));
        assertTrue(ex.getMessage().contains("32"), "错误信息应说明最小长度: " + ex.getMessage());
    }
}
