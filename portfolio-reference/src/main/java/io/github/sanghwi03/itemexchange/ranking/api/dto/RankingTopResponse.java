package io.github.sanghwi03.itemexchange.ranking.api.dto;

import java.util.List;

/** @param source REDIS(실시간) 또는 DATABASE(원장 직접 집계 — 성능 비교용) */
public record RankingTopResponse(String season, String source, List<RankingEntryResponse> entries) {
}
