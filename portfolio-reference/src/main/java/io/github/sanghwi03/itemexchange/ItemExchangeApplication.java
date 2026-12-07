package io.github.sanghwi03.itemexchange;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

// JWT로 직접 인증하므로 스프링 기본 로그인 사용자(자동 생성 비밀번호)는 끈다.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@EnableScheduling
public class ItemExchangeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ItemExchangeApplication.class, args);
    }
}
