package io.github.sanghwi03.itemexchange.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.user.domain.Role;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 스프링 없이 JwtProvider만 떼어서 검사하는 단위 테스트 (빠름) */
class JwtProviderTest {

    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC);
    private static final String SECRET = randomSecret();

    @Test
    @DisplayName("Access Token을 발급하고 다시 읽으면 userId와 권한이 그대로 나온다")
    void issueAndParse() {
        JwtProvider provider = provider(SECRET, NOW);

        TokenPair tokens = provider.issue(42L, Role.ADMIN);
        AuthUser authUser = provider.parseAccessToken(tokens.accessToken());

        assertThat(authUser.id()).isEqualTo(42L);
        assertThat(authUser.role()).isEqualTo(Role.ADMIN);
        assertThat(provider.parseRefreshToken(tokens.refreshToken())).isEqualTo(42L);
    }

    @Test
    @DisplayName("30분이 지나면 Access Token은 EXPIRED_TOKEN")
    void expiredAccessToken() {
        TokenPair tokens = provider(SECRET, NOW).issue(1L, Role.USER);
        JwtProvider thirtyOneMinutesLater = provider(SECRET, Clock.offset(NOW, Duration.ofMinutes(31)));

        assertErrorCode(() -> thirtyOneMinutesLater.parseAccessToken(tokens.accessToken()), ErrorCode.EXPIRED_TOKEN);
    }

    @Test
    @DisplayName("Refresh Token을 Access Token 자리에 넣으면 거절한다")
    void refreshTokenIsNotAccessToken() {
        JwtProvider provider = provider(SECRET, NOW);
        TokenPair tokens = provider.issue(1L, Role.USER);

        assertErrorCode(() -> provider.parseAccessToken(tokens.refreshToken()), ErrorCode.INVALID_TOKEN);
    }

    @Test
    @DisplayName("내용(payload)을 바꿔치기하면 서명이 맞지 않아 거절한다")
    void tamperedToken() {
        JwtProvider provider = provider(SECRET, NOW);
        String[] user1 = provider.issue(1L, Role.USER).accessToken().split("\\.");
        String[] admin2 = provider.issue(2L, Role.ADMIN).accessToken().split("\\.");
        String forged = user1[0] + "." + admin2[1] + "." + user1[2];

        assertErrorCode(() -> provider.parseAccessToken(forged), ErrorCode.INVALID_TOKEN);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰은 거절한다")
    void otherKey() {
        TokenPair tokens = provider(randomSecret(), NOW).issue(1L, Role.USER);

        assertErrorCode(() -> provider(SECRET, NOW).parseAccessToken(tokens.accessToken()), ErrorCode.INVALID_TOKEN);
    }

    private static JwtProvider provider(String secret, Clock clock) {
        return new JwtProvider(new JwtProperties(secret, false, "test-issuer",
                Duration.ofMinutes(30), Duration.ofDays(14)), clock);
    }

    private static String randomSecret() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private static void assertErrorCode(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
