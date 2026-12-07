package io.github.sanghwi03.itemexchange.auth;

import static io.github.sanghwi03.itemexchange.support.ApiTestClient.json;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.sanghwi03.itemexchange.support.ApiTestClient;
import io.github.sanghwi03.itemexchange.support.ApiTestClient.LoggedInUser;
import io.github.sanghwi03.itemexchange.support.IntegrationTestSupport;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@DisplayName("1단계: 회원 · JWT · 지갑")
class AuthApiTest extends IntegrationTestSupport {

    @Test
    @DisplayName("가입 → 로그인 → 시작 아이템 확인 → 충전 → 잔액/원장 조회")
    void signupLoginChargeFlow() throws Exception {
        LoggedInUser user = ApiTestClient.signupAndLogin(mockMvc, objectMapper);

        mockMvc.perform(user.authorize(get("/api/inventory")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.itemName == '포션')].quantity").value(hasItem(10)))
                .andExpect(jsonPath("$[?(@.itemName == '가죽 방패')].quantity").value(hasItem(2)))
                .andExpect(jsonPath("$[?(@.itemName == '롱소드')].quantity").value(hasItem(1)));

        mockMvc.perform(user.authorize(post("/api/wallet/charge"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("amount", 5_000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(5_000));

        mockMvc.perform(user.authorize(get("/api/wallet")))
                .andExpect(jsonPath("$.balance").value(5_000));

        mockMvc.perform(user.authorize(get("/api/wallet/logs")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("CHARGE"))
                .andExpect(jsonPath("$.content[0].amountDelta").value(5_000))
                .andExpect(jsonPath("$.content[0].balanceAfter").value(5_000));

        assertLedgerIsConsistent();
    }

    @Test
    @DisplayName("같은 이메일로 두 번 가입하면 409 USER_001")
    void duplicateEmail() throws Exception {
        LoggedInUser user = ApiTestClient.signupAndLogin(mockMvc, objectMapper);

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of(
                                "email", user.email().toUpperCase(), "password", "password123!", "nickname", "newnick1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_001"));
    }

    @Test
    @DisplayName("입력값 검증 실패 → 400 COMMON_001 + 어떤 필드가 왜 틀렸는지")
    void validation() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("email", "not-email", "password", "short", "nickname", "!!"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"))
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    @DisplayName("비밀번호가 틀리면 401 AUTH_005 (이메일이 없는 경우와 같은 응답)")
    void wrongPassword() throws Exception {
        LoggedInUser user = ApiTestClient.signupAndLogin(mockMvc, objectMapper);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("email", user.email(), "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_005"));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("email", "nobody@test.local", "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_005"));
    }

    @Test
    @DisplayName("토큰 없음 → 401 AUTH_001, 엉터리 토큰 → 401 AUTH_002, 일반 유저가 운영자 API → 403 AUTH_006")
    void securityErrors() throws Exception {
        mockMvc.perform(get("/api/wallet"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));

        mockMvc.perform(get("/api/wallet").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_002"));

        LoggedInUser user = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        mockMvc.perform(user.authorize(get("/api/admin/ledger/audit")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_006"));
    }

    @Test
    @DisplayName("공개 API(아이템 목록, 거래소 목록, 랭킹, Swagger 문서)는 로그인 없이 열린다")
    void publicEndpoints() throws Exception {
        mockMvc.perform(get("/api/items")).andExpect(status().isOk());
        mockMvc.perform(get("/api/listings")).andExpect(status().isOk());
        mockMvc.perform(get("/api/rankings/top")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Refresh Token 회전: 재발급하면 옛 토큰은 못 쓰고, 옛 토큰이 다시 오면 탈취로 보고 새 토큰까지 무효화")
    void refreshTokenRotation() throws Exception {
        LoggedInUser user = ApiTestClient.signupAndLogin(mockMvc, objectMapper);

        String reissued = mockMvc.perform(post("/api/auth/reissue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("refreshToken", user.refreshToken()))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newRefreshToken = objectMapper.readTree(reissued).get("refreshToken").asText();

        // 옛 토큰 재사용 → 거절 + 강제 로그아웃
        mockMvc.perform(post("/api/auth/reissue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("refreshToken", user.refreshToken()))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_004"));

        // 그래서 방금 받은 새 토큰도 더는 안 된다
        mockMvc.perform(post("/api/auth/reissue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("refreshToken", newRefreshToken))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_004"));
    }
}
