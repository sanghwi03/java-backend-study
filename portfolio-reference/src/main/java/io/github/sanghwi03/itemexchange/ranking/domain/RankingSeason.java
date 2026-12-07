package io.github.sanghwi03.itemexchange.ranking.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.IsoFields;

/**
 * 주간 랭킹 시즌. 월요일 00:00 ~ 다음 월요일 00:00 (Asia/Seoul).
 * 예: 2026-12-07(월) → id "2026-W50", Redis 키 "ranking:weekly:2026-W50"
 */
public record RankingSeason(String id, LocalDateTime startInclusive, LocalDateTime endExclusive) {

    private static final String KEY_PREFIX = "ranking:weekly:";

    public static RankingSeason of(LocalDateTime time) {
        LocalDate date = time.toLocalDate();
        int weekBasedYear = date.get(IsoFields.WEEK_BASED_YEAR);
        int week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        LocalDateTime start = date.with(DayOfWeek.MONDAY).atStartOfDay();
        return new RankingSeason("%d-W%02d".formatted(weekBasedYear, week), start, start.plusWeeks(1));
    }

    public String redisKey() {
        return KEY_PREFIX + id;
    }
}
