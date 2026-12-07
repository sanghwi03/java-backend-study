package io.github.sanghwi03.itemexchange.global.lock;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 매물 단위 락을 전략(PESSIMISTIC / REDIS)에 맞게 걸어 주는 템플릿.
 *
 * 핵심 규칙: "락 해제는 트랜잭션 커밋 뒤에".
 * - task 안에서 호출하는 서비스 메서드가 @Transactional 이라서, task가 끝나는 시점 = 커밋이 끝난 시점이다.
 * - 만약 트랜잭션 안에서 Redis 락을 풀면, 커밋 전에 다음 사람이 들어와 "아직 판매 중"인 옛 데이터를 읽게 된다.
 */
@Component
@RequiredArgsConstructor
public class ListingLockTemplate {

    private static final String KEY_PREFIX = "lock:listing:";

    private final RedisDistributedLock redisDistributedLock;
    private final LockProperties properties;

    public <T> T execute(Long listingId, ListingTask<T> task) {
        return execute(properties.listingStrategy(), listingId, task);
    }

    public <T> T execute(ListingLockStrategy strategy, Long listingId, ListingTask<T> task) {
        return switch (strategy) {
            // 트랜잭션 안에서 SELECT ... FOR UPDATE 로 잠근다 → 커밋/롤백 때 DB가 알아서 푼다
            case PESSIMISTIC -> task.run(true);
            // 트랜잭션 바깥에서 Redis 락을 잡고, 안에서는 평범한 SELECT
            case REDIS -> redisDistributedLock.executeWithLock(
                    KEY_PREFIX + listingId, properties.waitTime(), properties.leaseTime(), () -> task.run(false));
        };
    }

    @FunctionalInterface
    public interface ListingTask<T> {

        /** @param lockRowForUpdate true면 트랜잭션 안에서 매물 행을 FOR UPDATE로 잠가야 한다 */
        T run(boolean lockRowForUpdate);
    }
}
