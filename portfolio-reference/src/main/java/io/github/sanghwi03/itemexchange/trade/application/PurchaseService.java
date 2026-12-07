package io.github.sanghwi03.itemexchange.trade.application;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import io.github.sanghwi03.itemexchange.market.domain.MarketListing;
import io.github.sanghwi03.itemexchange.market.domain.MarketListingRepository;
import io.github.sanghwi03.itemexchange.trade.api.dto.PurchaseResponse;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLog;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLogRepository;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 구매 트랜잭션 본체. 이 메서드 하나가 "전부 성공 아니면 전부 취소"(원자성)의 단위다.
 *
 *   ① 매물 확인 → ② 돈 이동(구매자 -, 판매자 +) → ③ 아이템 이동(구매자 인벤토리 +)
 *   → ④ 매물 SOLD → ⑤ 원장 2줄(PURCHASE, SALE) → ⑥ 커밋 후 랭킹 반영(이벤트)
 *
 * 동시성은 바깥(PurchaseFacade + ListingLockTemplate)에서 잡은 락이 책임진다.
 */
@Service
@RequiredArgsConstructor
public class PurchaseService {

    private final MarketListingRepository listingRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final InventoryService inventoryService;
    private final TradeLogRepository tradeLogRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Transactional
    public PurchaseResponse purchase(Long buyerId, Long listingId, String idempotencyKey, boolean lockRowForUpdate) {
        MarketListing listing = (lockRowForUpdate
                ? listingRepository.findByIdForUpdate(listingId)
                : listingRepository.findById(listingId))
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));

        // 락을 잡은 "뒤에" 한 번 더 확인: 같은 키로 먼저 끝난 요청이 있으면 그 결과를 그대로 돌려준다.
        Optional<TradeLog> previous = tradeLogRepository.findByUserIdAndIdempotencyKey(buyerId, idempotencyKey);
        if (previous.isPresent()) {
            return toReplay(previous.get(), listingId);
        }
        if (!listing.isOnSale()) {
            throw new BusinessException(ErrorCode.LISTING_NOT_ON_SALE);
        }
        Long sellerId = listing.getSeller().getId();
        if (sellerId.equals(buyerId)) {
            throw new BusinessException(ErrorCode.CANNOT_BUY_OWN_LISTING);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        long totalPrice = listing.totalPrice();
        Long itemId = listing.getItem().getId();

        transferMoney(buyerId, sellerId, totalPrice, now);
        inventoryService.addItems(buyerId, itemId, listing.getQuantity(), now);
        listing.markSold(userRepository.getReferenceById(buyerId), now);

        long buyerBalance = userRepository.getBalance(buyerId);
        long sellerBalance = userRepository.getBalance(sellerId);
        tradeLogRepository.save(TradeLog.purchase(buyerId, sellerId, itemId, listingId, listing.getQuantity(),
                totalPrice, buyerBalance, idempotencyKey, now));
        tradeLogRepository.save(TradeLog.sale(sellerId, buyerId, itemId, listingId, totalPrice, sellerBalance, now));

        // 커밋이 성공한 뒤에만 랭킹에 반영된다. (RankingEventListener: AFTER_COMMIT)
        eventPublisher.publishEvent(new TradeCompletedEvent(buyerId, sellerId, totalPrice, now));

        return new PurchaseResponse(listingId, itemId, listing.getItem().getName(), listing.getQuantity(),
                totalPrice, buyerBalance, now, false);
    }

    /** 락 없이 "이미 처리된 요청인지"만 본다. 처리된 적 없으면 빈 Optional. */
    @Transactional(readOnly = true)
    public Optional<PurchaseResponse> findReplay(Long buyerId, Long listingId, String idempotencyKey) {
        return tradeLogRepository.findByUserIdAndIdempotencyKey(buyerId, idempotencyKey)
                .map(log -> toReplay(log, listingId));
    }

    /**
     * 데드락 방지: 두 유저 행을 항상 "id가 작은 쪽 먼저" 잠근다.
     * A→B 순서로 잠그는 트랜잭션과 B→A 순서로 잠그는 트랜잭션이 동시에 돌면 서로를 영원히 기다린다.
     */
    private void transferMoney(Long buyerId, Long sellerId, long amount, LocalDateTime now) {
        if (buyerId < sellerId) {
            debit(buyerId, amount, now);
            userRepository.credit(sellerId, amount, now);
        } else {
            userRepository.credit(sellerId, amount, now);
            debit(buyerId, amount, now);   // 여기서 실패해도 같은 트랜잭션이라 위의 입금도 함께 롤백된다
        }
    }

    private void debit(Long buyerId, long amount, LocalDateTime now) {
        if (userRepository.debitIfSufficient(buyerId, amount, now) == 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE);
        }
    }

    private PurchaseResponse toReplay(TradeLog log, Long requestedListingId) {
        if (!log.getListingId().equals(requestedListingId)) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
        String itemName = itemRepository.getByIdOrThrow(log.getItemId()).getName();
        return new PurchaseResponse(log.getListingId(), log.getItemId(), itemName, log.getQuantityDelta(),
                -log.getAmountDelta(), log.getBalanceAfter(), log.getCreatedAt(), true);
    }
}
