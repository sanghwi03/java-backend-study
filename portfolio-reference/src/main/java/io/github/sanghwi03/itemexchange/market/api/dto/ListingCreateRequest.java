package io.github.sanghwi03.itemexchange.market.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ListingCreateRequest(
        @NotNull(message = "itemId가 필요합니다.")
        Long itemId,

        @NotNull(message = "수량을 입력해 주세요.")
        @Min(value = 1, message = "1개 이상 등록할 수 있습니다.")
        @Max(value = 999, message = "한 번에 999개까지 등록할 수 있습니다.")
        Integer quantity,

        @NotNull(message = "가격을 입력해 주세요.")
        @Min(value = 1, message = "가격은 1골드 이상입니다.")
        @Max(value = 1_000_000_000, message = "가격은 10억 골드 이하입니다.")
        Long price
) {
}
