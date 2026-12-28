package com.jianai.app.auth.application;

import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PhoneVerificationService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    @org.springframework.beans.factory.annotation.Value("${jianai.phone.demo-inbox:false}")
    private boolean demoInbox;

    public enum Purpose { REGISTER, VERIFY, RESET }
    public record Send(@NotNull Purpose purpose, @NotBlank @Pattern(regexp="1[3-9][0-9]{9}") String phone) {}
    public record Proof(@NotBlank @Pattern(regexp="1[3-9][0-9]{9}") String phone,
                        @NotBlank @Size(max=36) String challengeId,
                        @NotBlank @Pattern(regexp="[0-9]{6}") String code) {}
    public record Reset(@NotNull @jakarta.validation.Valid Proof proof,
                        @NotBlank @Pattern(regexp="[\\x21-\\x7E]{8,64}") String password) {}
    public record Delivery(String challengeId, LocalDateTime expiresAt, boolean demo) {}
    public record DemoMessage(String phoneMasked,String purpose,String code,LocalDateTime expiresAt) {}
    private record Challenge(String id,String hash,LocalDateTime createdAt,LocalDateTime expiresAt,
                             int failures,LocalDateTime consumedAt) {}

    public boolean isDemoInbox() { return demoInbox; }

    @Transactional
    public Delivery request(Send input, Long currentUserId) {
        if (!demoInbox) throw new BizException(ErrorCode.CONFLICT,"当前环境未启用验证码发送渠道");
        String phone = input.phone();
        String phoneHash = hash(phone);
        if (input.purpose()==Purpose.VERIFY && (currentUserId==null || !matchesAccount(currentUserId,phoneHash))) {
            throw new BizException(ErrorCode.BAD_REQUEST,"请输入该账号绑定的手机号");
        }
        LocalDateTime now = LocalDateTime.now();
        String id = UUID.randomUUID().toString();
        String code = String.format(Locale.ROOT,"%06d",RANDOM.nextInt(1_000_000));
        String codeHash = passwords.encode(code);
        LocalDateTime expires = now.plusMinutes(5);
        String purpose = input.purpose().name();
        String masked = phone.substring(0,3)+"****"+phone.substring(7);
        boolean deliver = input.purpose()!=Purpose.RESET || verifiedUser(phoneHash)!=null;
        jdbc.update("""
                INSERT INTO t_ops_phone_code(id,phone_hash,phone_masked,purpose,code_hash,created_at,expires_at)
                VALUES (?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE purpose=t_ops_phone_code.purpose
                """,id,phoneHash,masked,purpose,codeHash,now,expires);
        Challenge previous = challenge(phoneHash,purpose);
        if (!id.equals(previous.id()) && previous.createdAt().plusSeconds(60).isAfter(now)) {
            throw new BizException(ErrorCode.BAD_REQUEST,"验证码发送间隔为 60 秒");
        }
        jdbc.update("""
                UPDATE t_ops_phone_code SET id=?,code_hash=?,demo_code=?,created_at=?,expires_at=?,
                    failed_attempts=0,consumed_at=NULL WHERE phone_hash=? AND purpose=?
                """,id,codeHash,deliver?code:null,now,expires,phoneHash,purpose);
        return new Delivery(id,expires,true);
    }

    @Transactional(noRollbackFor=BizException.class)
    public void consumeRegistration(Proof proof) { consume(proof,Purpose.REGISTER); }

    @Transactional(noRollbackFor=BizException.class)
    public void verify(Proof proof,long userId) {
        if (!matchesAccount(userId,hash(proof.phone()))) throw new BizException(ErrorCode.BAD_REQUEST,"请输入该账号绑定的手机号");
        consume(proof,Purpose.VERIFY);
        markVerified(userId);
    }

    public void markVerified(long userId) {
        jdbc.update("UPDATE t_sys_user SET phone_verified_at=NOW(6) WHERE id=? AND deleted=0",userId);
    }

    public boolean isVerified(long userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM t_sys_user WHERE id=? AND deleted=0 AND phone_verified_at IS NOT NULL",
                Integer.class,userId)>0;
    }

    @Transactional(noRollbackFor=BizException.class)
    public void reset(Reset input) {
        consume(input.proof(),Purpose.RESET);
        Long userId = verifiedUser(hash(input.proof().phone()));
        if (userId==null || jdbc.update("""
                UPDATE t_sys_user SET password_hash=?,version=version+1,updated_at=NOW(6)
                WHERE id=? AND status=1 AND deleted=0 AND phone_verified_at IS NOT NULL
                """,passwords.encode(input.password()),userId)!=1) throw invalidCode();
    }

    public DemoMessage demoMessage(String id) {
        if (!demoInbox) throw new BizException(ErrorCode.NOT_FOUND);
        return jdbc.query("""
                SELECT phone_masked,purpose,demo_code,expires_at FROM t_ops_phone_code
                WHERE id=? AND expires_at>NOW(6) AND consumed_at IS NULL AND failed_attempts<5 AND demo_code IS NOT NULL
                """,(r,n)->new DemoMessage(r.getString(1),r.getString(2),r.getString(3),r.getObject(4,LocalDateTime.class)),id)
                .stream().findFirst().orElseThrow(()->new BizException(ErrorCode.NOT_FOUND,"演示消息不存在或已失效"));
    }

    @Scheduled(fixedDelay=600000)
    public void purgeExpired() {
        jdbc.update("DELETE FROM t_ops_phone_code WHERE expires_at < NOW(6)-INTERVAL 1 DAY");
    }

    private void consume(Proof proof,Purpose purpose) {
        String phoneHash = hash(proof.phone());
        Challenge row = challenge(phoneHash,purpose.name());
        if (row==null || !row.id().equals(proof.challengeId()) || row.consumedAt()!=null ||
                row.failures()>=5 || !row.expiresAt().isAfter(LocalDateTime.now())) throw invalidCode();
        if (!passwords.matches(proof.code(),row.hash())) {
            jdbc.update("UPDATE t_ops_phone_code SET failed_attempts=failed_attempts+1 WHERE id=?",row.id());
            throw invalidCode();
        }
        jdbc.update("UPDATE t_ops_phone_code SET consumed_at=NOW(6),demo_code=NULL WHERE id=?",row.id());
    }

    private Challenge challenge(String hash,String purpose) {
        return jdbc.query("""
                SELECT id,code_hash,created_at,expires_at,failed_attempts,consumed_at
                FROM t_ops_phone_code WHERE phone_hash=? AND purpose=? FOR UPDATE
                """,(r,n)->new Challenge(r.getString(1),r.getString(2),r.getObject(3,LocalDateTime.class),
                r.getObject(4,LocalDateTime.class),r.getInt(5),r.getObject(6,LocalDateTime.class)),hash,purpose)
                .stream().findFirst().orElse(null);
    }

    private boolean matchesAccount(long id,String hash) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM t_sys_user u JOIN t_mbr_member m ON m.id=u.member_id
                WHERE u.id=? AND u.deleted=0 AND u.status=1 AND m.deleted=0 AND m.phone_hash=?
                """,Integer.class,id,hash)==1;
    }

    private Long verifiedUser(String hash) {
        return jdbc.query("""
                SELECT u.id FROM t_sys_user u JOIN t_mbr_member m ON m.id=u.member_id
                WHERE m.phone_hash=? AND m.deleted=0 AND u.deleted=0 AND u.status=1 AND u.phone_verified_at IS NOT NULL
                """,(r,n)->r.getLong(1),hash).stream().reduce((a,b)->0L).filter(id->id>0).orElse(null);
    }

    private static String hash(String phone) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(phone.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private BizException invalidCode() {
        return new BizException(ErrorCode.BAD_REQUEST,"验证码错误、已使用或已过期");
    }
}
