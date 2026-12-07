package io.github.sanghwi03.itemexchange.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sanghwi03.itemexchange.auth.api.dto.TokenResponse;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** MockMvc로 "진짜 HTTP 요청처럼" 가입·로그인하는 도우미 */
public final class ApiTestClient {

    public static final String TEST_PASSWORD = "password123!";   // 테스트 전용 값

    private ApiTestClient() {
    }

    public record LoggedInUser(Long userId, String email, String nickname, String accessToken, String refreshToken) {

        public MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request) {
            return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
    }

    public static LoggedInUser signupAndLogin(MockMvc mockMvc, ObjectMapper objectMapper) throws Exception {
        String unique = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String email = "player-" + unique + "@test.local";
        String nickname = "p_" + unique;

        String signupBody = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of(
                                "email", email, "password", TEST_PASSWORD, "nickname", nickname))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long userId = objectMapper.readTree(signupBody).get("userId").asLong();

        TokenResponse tokens = login(mockMvc, objectMapper, email, TEST_PASSWORD);
        return new LoggedInUser(userId, email, nickname, tokens.accessToken(), tokens.refreshToken());
    }

    public static TokenResponse login(MockMvc mockMvc, ObjectMapper objectMapper, String email, String password)
            throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readValue(body, TokenResponse.class);
    }

    public static String json(ObjectMapper objectMapper, Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
