package io.github.sanghwi03.itemexchange.auth.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * 유저별 "현재 유효한 Refresh Token"을 Redis에 1개만 저장한다. (원문 대신 SHA-256 해시 저장)
 *
 * 재발급할 때마다 새 토큰으로 바꾼다(Rotation).
 * 이미 바뀐 옛 토큰이 다시 들어오면 → 탈취 의심 → 저장값을 지워 강제 로그아웃시킨다.
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenStore {

    private static final String KEY_PREFIX = "auth:refresh:";

    /** 저장된 해시가 옛 토큰과 같을 때만 새 해시로 교체. 다르면 키를 지운다. (확인+교체를 원자적으로) */
    private static final RedisScript<Long> ROTATE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) == ARGV[1] then
                redis.call('set', KEYS[1], ARGV[2], 'PX', ARGV[3])
                return 1
            end
            redis.call('del', KEYS[1])
            return 0
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    public void save(Long userId, String refreshToken, Duration ttl) {
        redisTemplate.opsForValue().set(key(userId), sha256(refreshToken), ttl);
    }

    /** @return true면 교체 성공, false면 저장된 토큰과 달라서 실패(+ 강제 로그아웃) */
    public boolean rotate(Long userId, String oldToken, String newToken, Duration ttl) {
        Long result = redisTemplate.execute(ROTATE_SCRIPT, List.of(key(userId)),
                sha256(oldToken), sha256(newToken), String.valueOf(ttl.toMillis()));
        return result != null && result == 1L;
    }

    public void delete(Long userId) {
        redisTemplate.delete(key(userId));
    }

    private static String key(Long userId) {
        return KEY_PREFIX + userId;
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
