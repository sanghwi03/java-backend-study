package io.github.sanghwi03.itemexchange.wallet.api;

import io.github.sanghwi03.itemexchange.global.common.PageResponse;
import io.github.sanghwi03.itemexchange.global.security.AuthUser;
import io.github.sanghwi03.itemexchange.wallet.api.dto.ChargeRequest;
import io.github.sanghwi03.itemexchange.wallet.api.dto.TradeLogResponse;
import io.github.sanghwi03.itemexchange.wallet.api.dto.WalletResponse;
import io.github.sanghwi03.itemexchange.wallet.application.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "2. 지갑")
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @Operation(summary = "내 잔액 조회")
    @GetMapping
    public WalletResponse getWallet(@AuthenticationPrincipal AuthUser authUser) {
        return walletService.getWallet(authUser.id());
    }

    @Operation(summary = "테스트용 충전", description = "실제 결제 없이 골드를 충전합니다. (원장에 CHARGE 기록)")
    @PostMapping("/charge")
    public WalletResponse charge(@AuthenticationPrincipal AuthUser authUser,
                                 @Valid @RequestBody ChargeRequest request) {
        return walletService.charge(authUser.id(), request.amount());
    }

    @Operation(summary = "내 거래 원장 조회", description = "돈/아이템이 움직인 기록을 최신순으로 봅니다.")
    @GetMapping("/logs")
    public PageResponse<TradeLogResponse> getLogs(@AuthenticationPrincipal AuthUser authUser,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return walletService.getLogs(authUser.id(), page, size);
    }
}
