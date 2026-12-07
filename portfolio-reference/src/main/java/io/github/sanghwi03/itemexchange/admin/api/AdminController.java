package io.github.sanghwi03.itemexchange.admin.api;

import io.github.sanghwi03.itemexchange.item.api.dto.ItemCreateRequest;
import io.github.sanghwi03.itemexchange.item.api.dto.ItemResponse;
import io.github.sanghwi03.itemexchange.item.application.ItemService;
import io.github.sanghwi03.itemexchange.ranking.application.RankingService;
import io.github.sanghwi03.itemexchange.ranking.domain.RankingSeason;
import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditReport;
import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** ADMIN 권한만 호출 가능 (SecurityConfig: /api/admin/** → hasRole("ADMIN")) */
@Tag(name = "7. 운영자")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ItemService itemService;
    private final RankingService rankingService;
    private final LedgerAuditService ledgerAuditService;

    @Operation(summary = "아이템 마스터 추가")
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse createItem(@Valid @RequestBody ItemCreateRequest request) {
        return itemService.create(request);
    }

    @Operation(summary = "이번 시즌 랭킹을 원장 기준으로 재구축")
    @PostMapping("/rankings/rebuild")
    public Map<String, Object> rebuildRanking() {
        RankingSeason season = rankingService.currentSeason();
        int users = rankingService.rebuild(season);
        return Map.of("season", season.id(), "rankedUsers", users);
    }

    @Operation(summary = "원장 대사", description = "잔액·인벤토리·아이템 총량이 원장과 일치하는지 검사합니다.")
    @GetMapping("/ledger/audit")
    public LedgerAuditReport audit() {
        return ledgerAuditService.audit();
    }
}
