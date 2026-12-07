package io.github.sanghwi03.itemexchange.global.security;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.user.domain.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * JWT 발급 · 검증.
 * - Access Token(30분): 매 요청 Authorization 헤더에 실어 보낸다. 서버는 DB 조회 없이 서명만 확인한다.
 * - Refresh Token(14일): Access Token이 만료되면 새 토큰을 받는 용도. 서버(Redis)에 해시를 저장해 회수할 수 있게 한다.
 */
@Slf4j
@Component
public class JwtProvider {

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TYPE = "typ";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final JwtProperties properties;
    private final Clock clock;
    private final SecretKey key;

    public JwtProvider(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.key = resolveKey(properties);
    }

    public TokenPair issue(Long userId, Role role) {
        Instant now = clock.instant();
        String accessToken = Jwts.builder()
                .subject(String.valueOf(userId))
                .issuer(properties.issuer())
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .claim(CLAIM_ROLE, role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.accessTokenValidity())))
                .signWith(key)
                .compact();
        String refreshToken = Jwts.builder()
                .subject(String.valueOf(userId))
                .issuer(properties.issuer())
                .claim(CLAIM_TYPE, TYPE_REFRESH)
                .id(UUID.randomUUID().toString())   // 같은 초에 발급돼도 매번 다른 토큰이 되도록
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.refreshTokenValidity())))
                .signWith(key)
                .compact();
        return new TokenPair(accessToken, refreshToken, properties.accessTokenValidity().toSeconds());
    }

    /** Access Token을 검증하고 사용자 정보를 꺼낸다. 실패하면 INVALID_TOKEN / EXPIRED_TOKEN. */
    public AuthUser parseAccessToken(String token) {
        Claims claims = parse(token);
        if (!TYPE_ACCESS.equals(claims.get(CLAIM_TYPE, String.class))) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        try {
            return new AuthUser(Long.valueOf(claims.getSubject()), Role.valueOf(claims.get(CLAIM_ROLE, String.class)));
        } catch (RuntimeException e) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
    }

    /** Refresh Token을 검증하고 userId를 꺼낸다. */
    public Long parseRefreshToken(String token) {
        Claims claims = parse(token);
        if (!TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class))) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        try {
            return Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
    }

    public Duration refreshTokenValidity() {
        return properties.refreshTokenValidity();
    }

    private Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.issuer())
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ErrorCode.EXPIRED_TOKEN);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
    }

    private static SecretKey resolveKey(JwtProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.isBlank()) {
            if (!properties.allowEphemeralSecret()) {
                throw new IllegalStateException(
                        "JWT 서명 키가 없습니다. 환경 변수 JWT_SECRET(Base64, 256bit 이상)을 설정하세요.");
            }
            log.warn("JWT_SECRET이 없어 임시 키를 만들었습니다. 서버를 재시작하면 기존 토큰은 모두 무효가 됩니다. (로컬/테스트 전용)");
            return Jwts.SIG.HS256.key().build();
        }
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }
}
