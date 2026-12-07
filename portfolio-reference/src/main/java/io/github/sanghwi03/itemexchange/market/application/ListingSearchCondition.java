package io.github.sanghwi03.itemexchange.market.application;

import io.github.sanghwi03.itemexchange.market.api.dto.ListingSort;
import io.github.sanghwi03.itemexchange.market.domain.ListingStatus;

public record ListingSearchCondition(
        String keyword,
        Long itemId,
        Long sellerId,
        ListingStatus status,
        ListingSort sort,
        int page,
        int size
) {
}
