package io.github.sanghwi03.itemexchange.support;

import com.github.fppt.jedismock.RedisServer;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * jedis-mock: 자바로 구현된 Redis 서버. 진짜 Redis 설치 없이 테스트에서 TCP로 붙어 쓸 수 있다.
 * JVM 하나에 한 번만 띄우고(빈 포트 자동 선택), JVM이 끝날 때 내린다.
 */
public final class EmbeddedRedis {

    private static RedisServer server;

    private EmbeddedRedis() {
    }

    public static synchronized RedisServer start() {
        if (server == null) {
            try {
                RedisServer newServer = RedisServer.newRedisServer();
                newServer.start();
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        newServer.stop();
                    } catch (IOException ignored) {
                        // JVM 종료 중이라 무시
                    }
                }));
                server = newServer;
            } catch (IOException e) {
                throw new UncheckedIOException("내장 Redis를 시작하지 못했습니다.", e);
            }
        }
        return server;
    }
}
