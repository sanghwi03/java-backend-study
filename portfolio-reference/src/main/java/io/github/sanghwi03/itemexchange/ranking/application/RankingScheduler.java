package io.github.sanghwi03.itemexchange.ranking.application;

import io.github.sanghwi03.itemexchange.global.lock.RedisDistributedLock;
import io.github.sanghwi03.itemexchange.ranking.domain.RankingSeason;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 주기적으로 원장(DB) 기준으로 Redis 랭킹을 다시 맞춘다. (Redis 반영 누락·장애 복구)
 * 서버가 여러 대면 모두 이 스케줄을 돌리므로, 분산 락으로 "한 대만" 실행되게 한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RankingScheduler {

    private static final String LOCK_KEY = "lock:ranking:rebuild";
    private static final Duration LOCK_LEASE = Duration.ofMinutes(5);

    private final RankingService rankingService;
    private final RedisDistributedLock redisDistributedLock;

    @Scheduled(cron = "${app.ranking.rebuild-cron}", zone = "Asia/Seoul")
    public void rebuildCurrentSeason() {
        boolean executed = redisDistributedLock.executeIfAvailable(LOCK_KEY, LOCK_LEASE, () -> {
            RankingSeason season = rankingService.currentSeason();
            int count = rankingService.rebuild(season);
            log.info("랭킹 재구축 완료 season={} users={}", season.id(), count);
        });
        if (!executed) {
            log.debug("다른 서버가 랭킹 재구축 중이라 건너뜀");
        }
    }
}
