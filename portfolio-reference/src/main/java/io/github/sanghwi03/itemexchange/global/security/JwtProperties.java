package io.github.sanghwi03.itemexchange.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * application.yml 의 app.jwt.* 값을 담는 설정 객체.
 * (ASP.NET Core의 IOptions<JwtOptions> 와 같은 개념)
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("false") boolean allowEphemeralSecret,
        @DefaultValue("item-exchange") String issuer,
        @DefaultValue("30m") Duration accessTokenValidity,
        @DefaultValue("14d") Duration refreshTokenValidity
) {
}
