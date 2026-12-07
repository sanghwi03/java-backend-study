package io.github.sanghwi03.itemexchange.global.security;

public record TokenPair(String accessToken, String refreshToken, long accessTokenExpiresInSeconds) {
}
