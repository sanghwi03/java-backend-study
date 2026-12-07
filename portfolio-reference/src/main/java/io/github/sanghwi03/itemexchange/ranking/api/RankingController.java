package io.github.sanghwi03.itemexchange.ranking.api;

import io.github.sanghwi03.itemexchange.global.security.AuthUser;
import io.github.sanghwi03.itemexchange.ranking.api.dto.MyRankResponse;
import io.github.sanghwi03.itemexchange.ranking.api.dto.RankingTopResponse;
import io.github.sanghwi03.itemexchange.ranking.application.RankingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "6. 랭킹")
@RestController
@RequestMapping("/api/rankings")
@RequiredArgsConstructor
public class RankingController {

    private final RankingService rankingService;

    @Operation(summary = "주간 거래왕 TOP N (Redis)", description = "로그인 없이 볼 수 있습니다. limit 최대 100.")
    @GetMapping("/top")
    public RankingTopResponse top(@RequestParam(defaultValue = "10") int limit) {
        return rankingService.getTop(limit);
    }

    @Operation(summary = "주간 거래왕 TOP N (DB 직접 집계)", description = "Redis 도입 전/후 성능 비교(부하 테스트)용입니다.")
    @GetMapping("/top/db")
    public RankingTopResponse topFromDatabase(@RequestParam(defaultValue = "10") int limit) {
        return rankingService.getTopFromDatabase(limit);
    }

    @Operation(summary = "내 순위")
    @GetMapping("/me")
    public MyRankResponse me(@AuthenticationPrincipal AuthUser authUser) {
        return rankingService.getMyRank(authUser.id());
    }
}
