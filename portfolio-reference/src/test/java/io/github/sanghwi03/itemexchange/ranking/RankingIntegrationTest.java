package io.github.sanghwi03.itemexchange.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.ranking.api.dto.MyRankResponse;
import io.github.sanghwi03.itemexchange.ranking.api.dto.RankingEntryResponse;
import io.github.sanghwi03.itemexchange.ranking.api.dto.RankingTopResponse;
import io.github.sanghwi03.itemexchange.ranking.application.RankingService;
import io.github.sanghwi03.itemexchange.support.IntegrationTestSupport;
import io.github.sanghwi03.itemexchange.trade.application.PurchaseFacade;
import io.github.sanghwi03.itemexchange.user.domain.User;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 포트폴리오 핵심 ②: Redis ZSET 랭킹.
 * 점수 = 이번 주 거래액. 거래가 "커밋된 뒤에만" 반영되고, Redis가 날아가도 원장으로 똑같이 복구된다.
 */
@DisplayName("4단계: 실시간 랭킹 (Redis ZSET)")
class RankingIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private RankingService rankingService;

    @Autowired
    private PurchaseFacade purchaseFacade;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void syncRankingWithLedger() {
        rankingService.rebuild(rankingService.currentSeason());
    }

    @Test
    @DisplayName("구매가 커밋되면 구매자·판매자 모두 거래액만큼 점수가 오른다")
    void purchaseAddsScoreToBothSides() {
        User seller = fixtures.createUser("rank-seller");
        User buyer = fixtures.createUserWithBalance("rank-buyer", 100_000);
        Long listingId = fixtures.createListing(seller.getId(), "엘릭서", 3, 5_000);

        purchaseFacade.purchase(buyer.getId(), listingId, UUID.randomUUID().toString());

        assertThat(rankingService.getMyRank(buyer.getId()).score()).isEqualTo(15_000);
        assertThat(rankingService.getMyRank(seller.getId()).score()).isEqualTo(15_000);
        assertThat(rankingService.getMyRank(buyer.getId()).rank()).isNotNull();
    }

    @Test
    @DisplayName("실패(롤백)한 구매는 랭킹에 흔적을 남기지 않는다")
    void rolledBackPurchaseLeavesNoScore() {
        User seller = fixtures.createUser("rank-seller");
        User poorBuyer = fixtures.createUserWithBalance("rank-poor", 100);
        Long listingId = fixtures.createListing(seller.getId(), "엘릭서", 1, 5_000);

        assertThatThrownBy(() -> purchaseFacade.purchase(poorBuyer.getId(), listingId, UUID.randomUUID().toString()))
                .isInstanceOf(BusinessException.class);

        MyRankResponse myRank = rankingService.getMyRank(poorBuyer.getId());
        assertThat(myRank.rank()).isNull();
        assertThat(myRank.score()).isZero();
    }

    @Test
    @DisplayName("Redis 랭킹 = DB 원장 집계, 그리고 Redis 키가 통째로 날아가도 재구축하면 똑같이 돌아온다")
    void redisMatchesLedgerAndCanBeRebuilt() {
        // 다른 테스트의 작은 거래들보다 확실히 위에 오도록 큰 금액으로 3건 거래 → 6명이 TOP 6
        trade(900_000_001L);
        trade(800_000_002L);
        trade(700_000_003L);

        Map<Long, Long> fromRedis = scores(rankingService.getTop(6));
        Map<Long, Long> fromDatabase = scores(rankingService.getTopFromDatabase(6));
        assertThat(fromRedis).hasSize(6).isEqualTo(fromDatabase);

        redisTemplate.delete(rankingService.currentSeason().redisKey());   // 장애 상황 흉내
        assertThat(rankingService.getTop(6).entries()).isEmpty();

        rankingService.rebuild(rankingService.currentSeason());
        assertThat(scores(rankingService.getTop(6))).isEqualTo(fromDatabase);

        RankingTopResponse top = rankingService.getTop(6);
        assertThat(top.entries()).extracting(RankingEntryResponse::score).isSortedAccordingTo((a, b) -> Long.compare(b, a));
        assertThat(top.entries().get(0).rank()).isEqualTo(1);
    }

    private void trade(long price) {
        User seller = fixtures.createUser("whale-seller");
        User buyer = fixtures.createUserWithBalance("whale-buyer", price);
        Long listingId = fixtures.createListing(seller.getId(), "드래곤 슬레이어", 1, price);
        purchaseFacade.purchase(buyer.getId(), listingId, UUID.randomUUID().toString());
    }

    private static Map<Long, Long> scores(RankingTopResponse response) {
        return response.entries().stream()
                .collect(Collectors.toMap(RankingEntryResponse::userId, RankingEntryResponse::score));
    }
}
