package io.github.sanghwi03.itemexchange.wallet.api.dto;

import io.github.sanghwi03.itemexchange.trade.domain.TradeLog;
import io.github.sanghwi03.itemexchange.trade.domain.TradeType;
import java.time.LocalDateTime;

public record TradeLogResponse(
        Long id,
        TradeType type,
        Long itemId,
        Long listingId,
        Long counterpartyId,
        long amountDelta,
        int quantityDelta,
        long balanceAfter,
        LocalDateTime createdAt
) {

    public static TradeLogResponse from(TradeLog log) {
        return new TradeLogResponse(log.getId(), log.getType(), log.getItemId(), log.getListingId(),
                log.getCounterpartyId(), log.getAmountDelta(), log.getQuantityDelta(), log.getBalanceAfter(),
                log.getCreatedAt());
    }
}
