package io.github.sanghwi03.itemexchange.auth.api.dto;

import io.github.sanghwi03.itemexchange.global.security.TokenPair;

public record TokenResponse(String tokenType, String accessToken, long accessTokenExpiresIn, String refreshToken) {

    public static TokenResponse from(TokenPair tokens) {
        return new TokenResponse("Bearer", tokens.accessToken(), tokens.accessTokenExpiresInSeconds(),
                tokens.refreshToken());
    }
}
