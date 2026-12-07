package io.github.sanghwi03.itemexchange.market.application;

import io.github.sanghwi03.itemexchange.global.lock.ListingLockStrategy;
import io.github.sanghwi03.itemexchange.global.lock.ListingLockTemplate;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 락 + 트랜잭션 조립 담당. (Facade: 여러 부품을 순서대로 엮는 얇은 창구)
 * 일부러 @Transactional을 붙이지 않는다 → 락 안쪽에서 트랜잭션이 시작·커밋되게 하기 위해서.
 */
@Component
@RequiredArgsConstructor
public class MarketFacade {

    private final MarketService marketService;
    private final ListingLockTemplate listingLockTemplate;

    public ListingResponse cancel(Long sellerId, Long listingId) {
        return listingLockTemplate.execute(listingId,
                lockRow -> marketService.cancel(sellerId, listingId, lockRow));
    }

    /** 테스트에서 락 전략을 바꿔 가며 비교할 때 쓴다. */
    public ListingResponse cancel(Long sellerId, Long listingId, ListingLockStrategy strategy) {
        return listingLockTemplate.execute(strategy, listingId,
                lockRow -> marketService.cancel(sellerId, listingId, lockRow));
    }
}
