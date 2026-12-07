package io.github.sanghwi03.itemexchange;

import com.github.fppt.jedismock.RedisServer;
import io.github.sanghwi03.itemexchange.support.EmbeddedRedis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.boot.SpringApplication;

/**
 * MySQL·Redis 설치 없이 서버를 띄워 보는 실행용 main.
 * IntelliJ에서 이 파일의 ▶ 버튼을 누르거나, 터미널에서 ./gradlew bootTestRun
 *
 * - DB: H2 (MySQL 호환 모드, 메모리) — 끄면 데이터가 사라진다
 * - Redis: jedis-mock (자바로 만든 Redis 서버)
 * - dev 프로필: 데모 봇 5명 + 매물 + 거래 몇 건을 미리 만들어 둔다 (DevDataInitializer)
 *
 * 실행 후 브라우저에서 http://localhost:8080/swagger-ui.html
 */
public class TestItemExchangeApplication {

    public static void main(String[] args) {
        RedisServer redis = EmbeddedRedis.start();
        List<String> devArgs = new ArrayList<>(List.of(
                "--spring.profiles.active=dev",
                "--spring.data.redis.host=" + redis.getHost(),
                "--spring.data.redis.port=" + redis.getBindPort()));
        devArgs.addAll(Arrays.asList(args));
        SpringApplication.run(ItemExchangeApplication.class, devArgs.toArray(String[]::new));
    }
}
