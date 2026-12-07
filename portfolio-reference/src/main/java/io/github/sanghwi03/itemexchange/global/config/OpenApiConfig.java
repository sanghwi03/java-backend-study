package io.github.sanghwi03.itemexchange.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI(/swagger-ui.html)에 "Authorize" 버튼을 달아 JWT를 넣고 API를 바로 호출할 수 있게 한다. */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("게임 아이템 거래소 & 실시간 랭킹 API")
                        .version("v1")
                        .description("""
                                1) POST /api/auth/signup 으로 가입 (시작 아이템 지급)
                                2) POST /api/auth/login 으로 accessToken 받기
                                3) 오른쪽 위 Authorize 버튼에 accessToken 붙여넣기
                                4) 지갑 충전 → 매물 등록/구매 → 랭킹 확인
                                """))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
