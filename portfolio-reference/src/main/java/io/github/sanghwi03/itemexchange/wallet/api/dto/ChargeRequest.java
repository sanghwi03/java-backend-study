package io.github.sanghwi03.itemexchange.wallet.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ChargeRequest(
        @NotNull(message = "충전 금액을 입력해 주세요.")
        @Min(value = 1, message = "1골드 이상 충전할 수 있습니다.")
        @Max(value = 1_000_000, message = "한 번에 1,000,000골드까지 충전할 수 있습니다.")
        Long amount
) {
}
