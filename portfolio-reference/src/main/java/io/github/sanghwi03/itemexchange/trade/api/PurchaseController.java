package io.github.sanghwi03.itemexchange.trade.api;

import io.github.sanghwi03.itemexchange.global.security.AuthUser;
import io.github.sanghwi03.itemexchange.trade.api.dto.PurchaseResponse;
import io.github.sanghwi03.itemexchange.trade.application.PurchaseFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "5. 구매")
@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseFacade purchaseFacade;

    @Operation(summary = "매물 구매",
            description = """
                    Idempotency-Key: 클라이언트가 만든 고유값(예: UUID). 네트워크 오류로 같은 요청을 다시 보내도
                    같은 키라면 한 번만 결제되고, 두 번째부터는 replayed=true 로 처음 결과를 돌려줍니다.
                    """)
    @PostMapping("/{listingId}/purchase")
    public PurchaseResponse purchase(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long listingId,
            @Parameter(description = "요청마다 새로 만든 UUID", required = true)
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String idempotencyKey) {
        return purchaseFacade.purchase(authUser.id(), listingId, idempotencyKey);
    }
}
