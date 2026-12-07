package io.github.sanghwi03.itemexchange.trade.api.dto;

import java.time.LocalDateTime;

/**
 * @param replayed true면 "이미 처리된 같은 요청(같은 Idempotency-Key)"이라 결제 없이 이전 결과를 돌려준 것
 */
public record PurchaseResponse(
        Long listingId,
        Long itemId,
        String itemName,
        int quantity,
        long totalPrice,
        long balanceAfter,
        LocalDateTime purchasedAt,
        boolean replayed
) {
}
