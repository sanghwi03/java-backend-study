package io.github.sanghwi03.itemexchange.trade.application;

import java.time.LocalDateTime;

/** 거래 1건이 끝났다는 알림. 랭킹 점수 반영 등 "부가 작업"은 이 이벤트를 듣고 따로 처리한다. */
public record TradeCompletedEvent(Long buyerId, Long sellerId, long amount, LocalDateTime occurredAt) {
}
