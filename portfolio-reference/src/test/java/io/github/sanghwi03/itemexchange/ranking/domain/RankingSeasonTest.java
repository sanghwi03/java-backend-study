package io.github.sanghwi03.itemexchange.ranking.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RankingSeasonTest {

    @Test
    @DisplayName("월요일 00:00 ~ 다음 월요일 00:00 이 한 시즌이다")
    void weeklySeason() {
        RankingSeason season = RankingSeason.of(LocalDateTime.of(2026, 12, 9, 15, 30));

        assertThat(season.id()).isEqualTo("2026-W50");
        assertThat(season.startInclusive()).isEqualTo(LocalDateTime.of(2026, 12, 7, 0, 0));
        assertThat(season.endExclusive()).isEqualTo(LocalDateTime.of(2026, 12, 14, 0, 0));
        assertThat(season.redisKey()).isEqualTo("ranking:weekly:2026-W50");
    }

    @Test
    @DisplayName("일요일 23:59도 같은 주, 월요일 00:00부터 다음 시즌")
    void boundary() {
        assertThat(RankingSeason.of(LocalDateTime.of(2026, 12, 13, 23, 59, 59)).id()).isEqualTo("2026-W50");
        assertThat(RankingSeason.of(LocalDateTime.of(2026, 12, 14, 0, 0)).id()).isEqualTo("2026-W51");
    }

    @Test
    @DisplayName("연말연시는 ISO 주차 기준: 2027-01-01(금)은 2026년의 53번째 주")
    void yearBoundary() {
        RankingSeason season = RankingSeason.of(LocalDateTime.of(2027, 1, 1, 12, 0));

        assertThat(season.id()).isEqualTo("2026-W53");
        assertThat(season.startInclusive()).isEqualTo(LocalDateTime.of(2026, 12, 28, 0, 0));
    }
}
