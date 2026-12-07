package io.github.sanghwi03.itemexchange.ranking.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.ranking")
public record RankingProperties(
        @DefaultValue("100") int topMaxSize,
        @DefaultValue("30d") Duration keyTtl,
        @DefaultValue("0 */10 * * * *") String rebuildCron
) {
}
