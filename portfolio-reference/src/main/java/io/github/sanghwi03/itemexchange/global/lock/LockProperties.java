package io.github.sanghwi03.itemexchange.global.lock;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.lock")
public record LockProperties(
        @DefaultValue("PESSIMISTIC") ListingLockStrategy listingStrategy,
        @DefaultValue("3s") Duration waitTime,
        @DefaultValue("5s") Duration leaseTime
) {
}
