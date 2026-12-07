package io.github.sanghwi03.itemexchange.trade.application;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.global.lock.ListingLockStrategy;
import io.github.sanghwi03.itemexchange.global.lock.ListingLockTemplate;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.market.domain.ListingSnapshot;
import io.github.sanghwi03.itemexchange.market.domain.ListingStatus;
import io.github.sanghwi03.itemexchange.market.domain.MarketListingRepository;
import io.github.sanghwi03.itemexchange.trade.api.dto.PurchaseResponse;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * 구매 요청의 전체 흐름을 조립한다. (트랜잭션 없음 → 락 안쪽에서 트랜잭션이 열리고 닫힌다)
 *
 *  1. 멱등성 확인: 같은 Idempotency-Key로 이미 성공했다면 결제 없이 이전 결과 반환
 *  2. 빠른 실패: 락 없이 매물 상태를 보고, 이미 팔렸으면 락을 기다리지 않고 바로 거절
 *     (팔린 매물이 다시 ON_SALE이 되는 일은 없으므로 이 판단은 안전하다)
 *  3. 인벤토리 칸 준비: 트랜잭션 밖에서 미리 만들어 둔다
 *  4. 락 → 트랜잭션(PurchaseService) → 커밋 → 락 해제
 */
@Component
@RequiredArgsConstructor
public class PurchaseFacade {

    private final PurchaseService purchaseService;
    private final MarketListingRepository listingRepository;
    private final InventoryService inventoryService;
    private final ListingLockTemplate listingLockTemplate;

    public PurchaseResponse purchase(Long buyerId, Long listingId, String idempotencyKey) {
        return purchase(buyerId, listingId, idempotencyKey, null);
    }

    /** @param strategy null이면 설정값(app.lock.listing-strategy)을 쓴다. 테스트에서 전략을 비교할 때 지정한다. */
    public PurchaseResponse purchase(Long buyerId, Long listingId, String idempotencyKey,
                                     ListingLockStrategy strategy) {
        Optional<PurchaseResponse> replay = purchaseService.findReplay(buyerId, listingId, idempotencyKey);
        if (replay.isPresent()) {
            return replay.get();
        }

        ListingSnapshot snapshot = listingRepository.findSnapshotById(listingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
        if (snapshot.status() != ListingStatus.ON_SALE) {
            // 방금 위에서 확인한 직후에 "같은 키의 내 요청"이 먼저 커밋돼 팔렸을 수도 있다 → 한 번 더 확인
            return purchaseService.findReplay(buyerId, listingId, idempotencyKey)
                    .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_ON_SALE));
        }
        if (snapshot.sellerId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.CANNOT_BUY_OWN_LISTING);
        }
        prepareInventorySlot(buyerId, snapshot.itemId());

        ListingLockTemplate.ListingTask<PurchaseResponse> task =
                lockRow -> purchaseService.purchase(buyerId, listingId, idempotencyKey, lockRow);
        try {
            return strategy == null
                    ? listingLockTemplate.execute(listingId, task)
                    : listingLockTemplate.execute(strategy, listingId, task);
        } catch (DataIntegrityViolationException e) {
            // 같은 멱등키 요청이 거의 동시에 들어와 UNIQUE(user_id, idempotency_key)에 걸린 경우
            // → 먼저 끝난 쪽의 결과를 돌려준다.
            return purchaseService.findReplay(buyerId, listingId, idempotencyKey).orElseThrow(() -> e);
        }
    }

    private void prepareInventorySlot(Long buyerId, Long itemId) {
        try {
            inventoryService.ensureSlot(buyerId, itemId);
        } catch (DataIntegrityViolationException ignored) {
            // 다른 요청이 같은 칸을 방금 만들었다 → 이미 있으니 괜찮다
        }
    }
}
