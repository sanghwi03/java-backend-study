package io.github.sanghwi03.itemexchange.ranking.api.dto;

public record RankingEntryResponse(int rank, Long userId, String nickname, long score) {
}
