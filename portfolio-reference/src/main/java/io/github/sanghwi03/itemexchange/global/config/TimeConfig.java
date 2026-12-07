package io.github.sanghwi03.itemexchange.global.config;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * 시간은 전부 이 Clock 하나에서 가져온다.
 * - 랭킹 시즌(주간) 계산, 원장 시각, JWT 만료가 모두 같은 기준(Asia/Seoul)을 쓴다.
 * - 테스트에서 시간을 고정하고 싶으면 Clock 빈만 바꾸면 된다.
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class TimeConfig {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    /**
     * 마이크로초(1/1,000,000초) 단위로 끊어지는 시계.
     * DB 컬럼이 DATETIME(6)이라 그보다 정밀한 시각은 저장할 때 잘린다.
     * 처음부터 같은 정밀도로 만들어야 "첫 응답의 시각 = DB에 저장된 시각"이 된다. (멱등 재요청 응답이 첫 응답과 똑같아짐)
     */
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.system(SEOUL), Duration.ofNanos(1_000));
    }

    @Bean
    public DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
