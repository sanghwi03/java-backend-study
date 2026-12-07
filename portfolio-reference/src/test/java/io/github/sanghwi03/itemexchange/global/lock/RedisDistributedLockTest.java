package io.github.sanghwi03.itemexchange.global.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.support.IntegrationTestSupport;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisDistributedLockTest extends IntegrationTestSupport {

    private static final Duration WAIT = Duration.ofSeconds(5);
    private static final Duration LEASE = Duration.ofSeconds(5);

    @Autowired
    private RedisDistributedLock lock;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    @DisplayName("20개 스레드가 동시에 들어와도 임계 구역 안에는 항상 1개만 있다")
    void mutualExclusion() throws Exception {
        String key = newKey();
        int threads = 20;
        AtomicInteger inside = new AtomicInteger();
        AtomicInteger maxInside = new AtomicInteger();
        AtomicInteger completed = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService executor = Executors.newFixedThreadPool(threads);

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    start.await();
                    lock.executeWithLock(key, WAIT, LEASE, () -> {
                        maxInside.accumulateAndGet(inside.incrementAndGet(), Math::max);
                        sleep(5);
                        inside.decrementAndGet();
                        return completed.incrementAndGet();
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
                return null;
            });
        }
        start.countDown();
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        executor.shutdownNow();

        assertThat(maxInside.get()).isEqualTo(1);
        assertThat(completed.get()).isEqualTo(threads);
        assertThat(redisTemplate.hasKey(key)).isFalse();
    }

    @Test
    @DisplayName("이미 누가 잡고 있으면 waitTime 뒤 LOCK_ACQUISITION_FAILED")
    void failsWhenHeld() {
        String key = newKey();
        redisTemplate.opsForValue().set(key, "someone-else", Duration.ofSeconds(10));

        assertThatThrownBy(() -> lock.executeWithLock(key, Duration.ofMillis(200), LEASE, () -> "never"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LOCK_ACQUISITION_FAILED);
        assertThat(lock.executeIfAvailable(key, LEASE, () -> { })).isFalse();
        redisTemplate.delete(key);
    }

    @Test
    @DisplayName("내 락이 만료돼 남이 가져간 경우, 남의 락은 지우지 않는다 (토큰 비교 후 삭제)")
    void doesNotReleaseOthersLock() {
        String key = newKey();

        lock.executeWithLock(key, WAIT, LEASE, () -> {
            // 작업이 너무 길어져 내 락이 만료되고 다른 서버가 새로 잡은 상황을 흉내 낸다
            redisTemplate.opsForValue().set(key, "other-owner-token", Duration.ofSeconds(10));
            return null;
        });

        assertThat(redisTemplate.opsForValue().get(key)).isEqualTo("other-owner-token");
        redisTemplate.delete(key);
    }

    @Test
    @DisplayName("leaseTime이 지나면 락이 자동으로 풀린다 (락을 잡은 서버가 죽어도 영원히 잠기지 않음)")
    void leaseExpires() {
        String key = newKey();
        redisTemplate.opsForValue().set(key, "crashed-server", Duration.ofMillis(300));

        String result = lock.executeWithLock(key, Duration.ofSeconds(3), LEASE, () -> "acquired");

        assertThat(result).isEqualTo("acquired");
    }

    private static String newKey() {
        return "lock:test:" + UUID.randomUUID();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
