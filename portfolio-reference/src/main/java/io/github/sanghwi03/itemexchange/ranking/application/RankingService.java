package io.github.sanghwi03.itemexchange.ranking.application;

import io.github.sanghwi03.itemexchange.ranking.api.dto.MyRankResponse;
import io.github.sanghwi03.itemexchange.ranking.api.dto.RankingEntryResponse;
import io.github.sanghwi03.itemexchange.ranking.api.dto.RankingTopResponse;
import io.github.sanghwi03.itemexchange.ranking.domain.RankingSeason;
import io.github.sanghwi03.itemexchange.trade.application.TradeCompletedEvent;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLogRepository;
import io.github.sanghwi03.itemexchange.trade.domain.TradeType;
import io.github.sanghwi03.itemexchange.trade.domain.UserScore;
import io.github.sanghwi03.itemexchange.user.domain.User;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주간 "거래왕" 랭킹. 점수 = 이번 주 거래액 합계(산 금액 + 판 금액).
 *
 * - 원본(진실)은 DB 원장(trade_logs). Redis ZSET은 빠른 조회를 위한 "사본"이다.
 * - 거래가 커밋되면 ZINCRBY로 바로 반영 → TOP 100 조회는 ZREVRANGE 한 번 (O(log N + 100))
 * - Redis가 날아가거나 반영이 누락돼도 rebuild()로 원장에서 다시 만들 수 있다.
 */
@Service
@RequiredArgsConstructor
public class RankingService {

    public static final String SOURCE_REDIS = "REDIS";
    public static final String SOURCE_DATABASE = "DATABASE";
    private static final List<TradeType> SCORE_TYPES = List.of(TradeType.PURCHASE, TradeType.SALE);
    private static final int REBUILD_CHUNK_SIZE = 1_000;

    private final StringRedisTemplate redisTemplate;
    private final TradeLogRepository tradeLogRepository;
    private final UserRepository userRepository;
    private final RankingProperties properties;
    private final Clock clock;

    public RankingSeason currentSeason() {
        return RankingSeason.of(LocalDateTime.now(clock));
    }

    /** 거래 1건 → 구매자·판매자 모두 거래액만큼 점수 + */
    public void addTradeScore(TradeCompletedEvent event) {
        String key = RankingSeason.of(event.occurredAt()).redisKey();
        ZSetOperations<String, String> zSet = redisTemplate.opsForZSet();
        zSet.incrementScore(key, String.valueOf(event.buyerId()), event.amount());
        zSet.incrementScore(key, String.valueOf(event.sellerId()), event.amount());
        redisTemplate.expire(key, properties.keyTtl());
    }

    /** Redis 랭킹 TOP N */
    public RankingTopResponse getTop(int limit) {
        RankingSeason season = currentSeason();
        Set<TypedTuple<String>> tuples = redisTemplate.opsForZSet()
                .reverseRangeWithScores(season.redisKey(), 0, clampLimit(limit) - 1L);
        List<UserScore> scores = new ArrayList<>();
        if (tuples != null) {
            for (TypedTuple<String> tuple : tuples) {
                if (tuple.getValue() != null && tuple.getScore() != null) {
                    scores.add(new UserScore(Long.valueOf(tuple.getValue()), tuple.getScore().longValue()));
                }
            }
        }
        return new RankingTopResponse(season.id(), SOURCE_REDIS, toEntries(scores));
    }

    /** 같은 결과를 DB 원장에서 직접 GROUP BY로 계산한다. (Redis 도입 전/후 성능 비교용) */
    @Transactional(readOnly = true)
    public RankingTopResponse getTopFromDatabase(int limit) {
        RankingSeason season = currentSeason();
        List<UserScore> scores = tradeLogRepository.sumScores(SCORE_TYPES,
                season.startInclusive(), season.endExclusive(), PageRequest.of(0, clampLimit(limit)));
        return new RankingTopResponse(season.id(), SOURCE_DATABASE, toEntries(scores));
    }

    public MyRankResponse getMyRank(Long userId) {
        RankingSeason season = currentSeason();
        ZSetOperations<String, String> zSet = redisTemplate.opsForZSet();
        Long zeroBasedRank = zSet.reverseRank(season.redisKey(), String.valueOf(userId));
        Double score = zSet.score(season.redisKey(), String.valueOf(userId));
        return new MyRankResponse(
                season.id(),
                zeroBasedRank == null ? null : zeroBasedRank + 1,
                score == null ? 0L : score.longValue());
    }

    /**
     * 원장(DB)으로 시즌 랭킹을 처음부터 다시 만든다.
     * 임시 키에 다 채운 다음 RENAME으로 한 번에 바꿔치기 → 재구축 도중에도 조회는 옛 랭킹을 정상적으로 본다.
     * @return 랭킹에 올라간 유저 수
     */
    @Transactional(readOnly = true)
    public int rebuild(RankingSeason season) {
        List<UserScore> scores = tradeLogRepository.sumScores(SCORE_TYPES,
                season.startInclusive(), season.endExclusive(), Pageable.unpaged());
        String key = season.redisKey();
        if (scores.isEmpty()) {
            redisTemplate.delete(key);
            return 0;
        }
        String tempKey = key + ":rebuild";
        redisTemplate.delete(tempKey);
        for (int from = 0; from < scores.size(); from += REBUILD_CHUNK_SIZE) {
            Set<TypedTuple<String>> chunk = new HashSet<>();
            for (UserScore score : scores.subList(from, Math.min(from + REBUILD_CHUNK_SIZE, scores.size()))) {
                chunk.add(TypedTuple.of(String.valueOf(score.userId()), score.score().doubleValue()));
            }
            redisTemplate.opsForZSet().add(tempKey, chunk);
        }
        redisTemplate.rename(tempKey, key);
        redisTemplate.expire(key, properties.keyTtl());
        return scores.size();
    }

    private List<RankingEntryResponse> toEntries(List<UserScore> scores) {
        List<Long> userIds = scores.stream().map(UserScore::userId).toList();
        Map<Long, String> nicknames = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname, (a, b) -> a));
        List<RankingEntryResponse> entries = new ArrayList<>(scores.size());
        for (int i = 0; i < scores.size(); i++) {
            UserScore score = scores.get(i);
            entries.add(new RankingEntryResponse(i + 1, score.userId(),
                    nicknames.getOrDefault(score.userId(), "(알 수 없음)"), score.score()));
        }
        return entries;
    }

    private int clampLimit(int limit) {
        return Math.clamp(limit, 1, properties.topMaxSize());
    }
}
