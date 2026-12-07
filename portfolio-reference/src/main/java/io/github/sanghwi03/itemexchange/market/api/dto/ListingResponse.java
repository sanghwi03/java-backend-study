package io.github.sanghwi03.itemexchange.market.api.dto;

import io.github.sanghwi03.itemexchange.item.domain.ItemGrade;
import io.github.sanghwi03.itemexchange.market.domain.ListingStatus;
import io.github.sanghwi03.itemexchange.market.domain.MarketListing;
import java.time.LocalDateTime;

/**
 * 매물 응답. 목록 조회 쿼리에서 이 생성자를 바로 호출한다(DTO 프로젝션) → 엔티티를 거치지 않아 N+1이 없다.
 */
public record ListingResponse(
        Long listingId,
        Long itemId,
        String itemName,
        ItemGrade grade,
        Integer quantity,
        Long price,
        Long totalPrice,
        ListingStatus status,
        Long sellerId,
        String sellerNickname,
        LocalDateTime createdAt
) {

    public static ListingResponse from(MarketListing listing) {
        return new ListingResponse(
                listing.getId(),
                listing.getItem().getId(),
                listing.getItem().getName(),
                listing.getItem().getGrade(),
                listing.getQuantity(),
                listing.getPrice(),
                listing.totalPrice(),
                listing.getStatus(),
                listing.getSeller().getId(),
                listing.getSeller().getNickname(),
                listing.getCreatedAt());
    }
}
