package io.github.sanghwi03.itemexchange.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fppt.jedismock.RedisServer;
import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditReport;
import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditService;
import org.assertj.core.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 통합 테스트 공통 부모. 스프링 컨텍스트를 한 번 띄워 모든 테스트 클래스가 재사용한다. (컨텍스트 캐싱)
 * 테스트끼리 데이터가 섞이지 않도록, 각 테스트는 TestDataFactory로 "자기만의" 유저/매물을 새로 만든다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDataFactory.class)   // @TestComponent는 자동 스캔에서 빠지므로 직접 등록
@ActiveProfiles(resolver = TestProfileResolver.class)
public abstract class IntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected TestDataFactory fixtures;

    @Autowired
    protected LedgerAuditService ledgerAuditService;

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        if ("test".equals(TestProfileResolver.activeProfile())) {
            RedisServer redis = EmbeddedRedis.start();
            registry.add("spring.data.redis.host", redis::getHost);
            registry.add("spring.data.redis.port", redis::getBindPort);
        }
    }

    /** 원장 대사: 테스트가 끝난 뒤 돈·아이템이 한 푼도 어긋나지 않았는지 확인 */
    protected void assertLedgerIsConsistent() {
        LedgerAuditReport report = ledgerAuditService.audit();
        Assertions.assertThat(report.healthy())
                .as("원장 대사 결과: %s", report)
                .isTrue();
    }
}
