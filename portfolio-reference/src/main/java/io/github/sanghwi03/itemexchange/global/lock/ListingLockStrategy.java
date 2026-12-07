package io.github.sanghwi03.itemexchange.global.lock;

/**
 * 매물 하나를 동시에 여러 명이 건드릴 때(구매/취소) 순서를 세우는 방법.
 */
public enum ListingLockStrategy {

    /** DB 비관적 락: SELECT ... FOR UPDATE 로 매물 행을 잠근다. 대기 줄이 DB 커넥션에 생긴다. */
    PESSIMISTIC,

    /** Redis 분산 락: 트랜잭션 시작 전에 Redis 락을 잡는다. 대기 줄이 Redis에 생기고 DB 커넥션은 아낀다. */
    REDIS
}
