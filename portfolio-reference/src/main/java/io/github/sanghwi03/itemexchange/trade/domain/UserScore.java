package io.github.sanghwi03.itemexchange.trade.domain;

/** 랭킹 집계 결과 한 줄: 유저별 거래액 합계 */
public record UserScore(Long userId, Long score) {
}
