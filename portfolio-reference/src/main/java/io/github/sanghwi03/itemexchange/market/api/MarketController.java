package io.github.sanghwi03.itemexchange.market.api;

import io.github.sanghwi03.itemexchange.global.common.PageResponse;
import io.github.sanghwi03.itemexchange.global.security.AuthUser;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingCreateRequest;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingResponse;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingSort;
import io.github.sanghwi03.itemexchange.market.application.ListingSearchCondition;
import io.github.sanghwi03.itemexchange.market.application.MarketFacade;
import io.github.sanghwi03.itemexchange.market.application.MarketService;
import io.github.sanghwi03.itemexchange.market.domain.ListingStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "4. 거래소")
@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class MarketController {

    private final MarketService marketService;
    private final MarketFacade marketFacade;

    @Operation(summary = "거래소 목록 검색", description = "keyword는 아이템 이름 앞부분 일치입니다. 로그인 없이 볼 수 있습니다.")
    @GetMapping
    public PageResponse<ListingResponse> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long itemId,
            @RequestParam(defaultValue = "ON_SALE") ListingStatus status,
            @RequestParam(defaultValue = "LATEST") ListingSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return marketService.search(new ListingSearchCondition(keyword, itemId, null, status, sort, page, size));
    }

    @Operation(summary = "내가 등록한 매물")
    @GetMapping("/me")
    public PageResponse<ListingResponse> myListings(
            @AuthenticationPrincipal AuthUser authUser,
            @RequestParam(defaultValue = "ON_SALE") ListingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return marketService.search(new ListingSearchCondition(
                null, null, authUser.id(), status, ListingSort.LATEST, page, size));
    }

    @Operation(summary = "매물 상세")
    @GetMapping("/{listingId}")
    public ListingResponse getListing(@PathVariable Long listingId) {
        return marketService.getListing(listingId);
    }

    @Operation(summary = "판매 등록", description = "등록한 수량만큼 인벤토리에서 빠져 거래소에 맡겨집니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse register(@AuthenticationPrincipal AuthUser authUser,
                                    @Valid @RequestBody ListingCreateRequest request) {
        return marketService.register(authUser.id(), request);
    }

    @Operation(summary = "등록 취소", description = "맡겨 둔 아이템을 인벤토리로 돌려받습니다.")
    @PostMapping("/{listingId}/cancel")
    public ListingResponse cancel(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long listingId) {
        return marketFacade.cancel(authUser.id(), listingId);
    }
}
