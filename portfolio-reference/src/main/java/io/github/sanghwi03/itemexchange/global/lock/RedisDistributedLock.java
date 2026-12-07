package io.github.sanghwi03.itemexchange.global.lock;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Redis로 만든 분산 락. 서버가 여러 대여도 "한 번에 한 명만" 들어가게 한다.
 *
 * 동작 원리
 * 1) 잠그기:  SET lock:key {내 토큰} NX PX {leaseTime}
 *    - NX: 키가 없을 때만 성공 → 먼저 잡은 한 명만 성공
 *    - PX: 만료 시간 → 락을 잡은 서버가 죽어도 leaseTime 뒤에 자동으로 풀린다 (영원히 잠기는 것 방지)
 * 2) 풀기:  "값이 내 토큰일 때만 DEL" 을 Lua 스크립트로 한 번에(원자적으로) 실행
 *    - 그냥 DEL 하면, 내 락이 만료된 뒤 다른 사람이 잡은 락을 내가 지워 버리는 사고가 난다.
 *
 * C#의 lock/SemaphoreSlim은 프로세스 하나 안에서만 통한다. 서버가 2대면 각자 따로 잠그므로 의미가 없다.
 * 그래서 모든 서버가 함께 보는 Redis에 락을 둔다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisDistributedLock {

    private static final RedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            end
            return 0
            """, Long.class);

    private static final long INITIAL_BACKOFF_MILLIS = 5;
    private static final long MAX_BACKOFF_MILLIS = 100;

    private final StringRedisTemplate redisTemplate;

    /**
     * 락을 잡은 상태에서 action을 실행하고, 끝나면(성공/실패 상관없이) 락을 푼다.
     * waitTime 안에 락을 못 잡으면 LOCK_ACQUISITION_FAILED.
     */
    public <T> T executeWithLock(String key, Duration waitTime, Duration leaseTime, Supplier<T> action) {
        String token = UUID.randomUUID().toString();
        if (!tryLock(key, token, waitTime, leaseTime)) {
            throw new BusinessException(ErrorCode.LOCK_ACQUISITION_FAILED);
        }
        try {
            return action.get();
        } finally {
            unlock(key, token);
        }
    }

    /**
     * 기다리지 않고 한 번만 시도한다. 이미 누가 잡고 있으면 실행하지 않고 false.
     * (예: 서버 여러 대 중 한 대만 스케줄 작업을 돌리고 싶을 때)
     */
    public boolean executeIfAvailable(String key, Duration leaseTime, Runnable action) {
        String token = UUID.randomUUID().toString();
        if (!acquire(key, token, leaseTime)) {
            return false;
        }
        try {
            action.run();
            return true;
        } finally {
            unlock(key, token);
        }
    }

    private boolean tryLock(String key, String token, Duration waitTime, Duration leaseTime) {
        long deadline = System.nanoTime() + waitTime.toNanos();
        long backoff = INITIAL_BACKOFF_MILLIS;
        while (true) {
            if (acquire(key, token, leaseTime)) {
                return true;
            }
            long remainingMillis = (deadline - System.nanoTime()) / 1_000_000;
            if (remainingMillis <= 0) {
                return false;
            }
            // 모두가 같은 박자로 재시도하면 또 부딪히므로 약간의 무작위(jitter)를 섞는다.
            long sleep = Math.min(backoff + ThreadLocalRandom.current().nextLong(backoff + 1), remainingMillis);
            try {
                Thread.sleep(sleep);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            backoff = Math.min(backoff * 2, MAX_BACKOFF_MILLIS);
        }
    }

    private boolean acquire(String key, String token, Duration leaseTime) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, token, leaseTime));
    }

    private void unlock(String key, String token) {
        try {
            Long released = redisTemplate.execute(UNLOCK_SCRIPT, List.of(key), token);
            if (released == null || released == 0) {
                log.warn("락이 이미 만료되어 다른 요청이 가져갔습니다. key={} (leaseTime을 작업 시간보다 넉넉히 잡아야 함)", key);
            }
        } catch (RuntimeException e) {
            // 풀기에 실패해도 leaseTime이 지나면 자동으로 풀린다.
            log.error("락 해제 실패 key={}", key, e);
        }
    }
}
