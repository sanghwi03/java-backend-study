package io.github.sanghwi03.itemexchange.ranking.api.dto;

/** @param rank 순위(1부터). 이번 시즌 거래가 없으면 null */
public record MyRankResponse(String season, Long rank, long score) {
}
