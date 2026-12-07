package io.github.sanghwi03.itemexchange.market.application;

import io.github.sanghwi03.itemexchange.global.common.PageResponse;
import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.inventory.domain.UserItemRepository;
import io.github.sanghwi03.itemexchange.item.domain.Item;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingCreateRequest;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingResponse;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingSort;
import io.github.sanghwi03.itemexchange.market.domain.ListingStatus;
import io.github.sanghwi03.itemexchange.market.domain.MarketListing;
import io.github.sanghwi03.itemexchange.market.domain.MarketListingRepository;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLog;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLogRepository;
import io.github.sanghwi03.itemexchange.user.domain.User;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class MarketService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MarketListingRepository listingRepository;
    private final ItemRepository itemRepository;
    private final UserRepository userRepository;
    private final UserItemRepository userItemRepository;
    private final InventoryService inventoryService;
    private final TradeLogRepository tradeLogRepository;
    private final Clock clock;

    /**
     * 판매 등록.
     * 1) 인벤토리에서 수량을 "조건부로" 뺀다 (가진 것보다 많이 못 뺌) → 거래소에 맡김(에스크로)
     * 2) 매물 생성 3) 원장 LIST 기록. 셋 중 하나라도 실패하면 전부 롤백.
     */
    @Transactional
    public ListingResponse register(Long sellerId, ListingCreateRequest request) {
        Item item = itemRepository.getByIdOrThrow(request.itemId());
        LocalDateTime now = LocalDateTime.now(clock);

        int updated = userItemRepository.decreaseIfEnough(sellerId, item.getId(), request.quantity(), now);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_ITEM);
        }
        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        MarketListing listing = listingRepository.save(
                MarketListing.create(seller, item, request.quantity(), request.price()));

        tradeLogRepository.save(TradeLog.list(sellerId, item.getId(), listing.getId(), request.quantity(),
                userRepository.getBalance(sellerId), now));
        return ListingResponse.from(listing);
    }

    @Transactional(readOnly = true)
    public PageResponse<ListingResponse> search(ListingSearchCondition condition) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(condition.page(), 0),
                Math.clamp(condition.size(), 1, MAX_PAGE_SIZE),
                (condition.sort() == null ? ListingSort.LATEST : condition.sort()).toSort());
        String keyword = StringUtils.hasText(condition.keyword()) ? condition.keyword().trim() : null;
        ListingStatus status = condition.status() == null ? ListingStatus.ON_SALE : condition.status();

        return PageResponse.from(listingRepository.search(
                status, condition.itemId(), condition.sellerId(), keyword, pageRequest));
    }

    @Transactional(readOnly = true)
    public ListingResponse getListing(Long listingId) {
        return listingRepository.findDetailById(listingId)
                .map(ListingResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
    }

    /**
     * 등록 취소: 맡겨 둔 아이템을 판매자 인벤토리로 돌려준다.
     * 구매와 동시에 일어날 수 있으므로 MarketFacade가 구매와 "같은 락"을 잡은 상태에서 호출한다.
     */
    @Transactional
    public ListingResponse cancel(Long sellerId, Long listingId, boolean lockRowForUpdate) {
        MarketListing listing = (lockRowForUpdate
                ? listingRepository.findByIdForUpdate(listingId)
                : listingRepository.findById(listingId))
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
        if (!listing.isOwnedBy(sellerId)) {
            throw new BusinessException(ErrorCode.NOT_LISTING_OWNER);
        }
        listing.cancel();

        LocalDateTime now = LocalDateTime.now(clock);
        Long itemId = listing.getItem().getId();
        inventoryService.addItems(sellerId, itemId, listing.getQuantity(), now);
        tradeLogRepository.save(TradeLog.cancel(sellerId, itemId, listing.getId(), listing.getQuantity(),
                userRepository.getBalance(sellerId), now));
        return ListingResponse.from(listing);
    }
}
