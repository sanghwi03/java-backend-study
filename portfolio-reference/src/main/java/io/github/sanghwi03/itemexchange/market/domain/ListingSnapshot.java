package io.github.sanghwi03.itemexchange.market.domain;

/** 락 없이 빠르게 읽은 매물 요약. "이미 팔린 매물"은 락을 기다리지 않고 바로 거절하는 데 쓴다. */
public record ListingSnapshot(Long listingId, Long itemId, Long sellerId, ListingStatus status) {
}
