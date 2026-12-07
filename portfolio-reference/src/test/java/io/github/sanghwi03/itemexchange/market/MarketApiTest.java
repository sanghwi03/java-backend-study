package io.github.sanghwi03.itemexchange.market;

import static io.github.sanghwi03.itemexchange.support.ApiTestClient.json;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.sanghwi03.itemexchange.support.ApiTestClient;
import io.github.sanghwi03.itemexchange.support.ApiTestClient.LoggedInUser;
import io.github.sanghwi03.itemexchange.support.IntegrationTestSupport;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("2·3단계: 거래소 등록 · 검색 · 구매 · 취소 (HTTP)")
class MarketApiTest extends IntegrationTestSupport {

    @Test
    @DisplayName("등록 → 검색 → 구매 → 같은 키 재요청은 결제 없이 같은 결과 → 원장 대사 통과")
    void fullTradeFlow() throws Exception {
        LoggedInUser seller = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        LoggedInUser buyer = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        Long longswordId = fixtures.itemId("롱소드");

        Long listingId = register(seller, longswordId, 1, 3_000)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ON_SALE"))
                .andExpect(jsonPath("$.totalPrice").value(3_000))
                .andReturnListingId();

        // 등록한 롱소드는 인벤토리에서 빠져 거래소에 맡겨졌다
        mockMvc.perform(seller.authorize(get("/api/inventory")))
                .andExpect(jsonPath("$[?(@.itemName == '롱소드')]").value(empty()));

        // 로그인 없이 검색 (이름 앞부분 일치)
        mockMvc.perform(get("/api/listings").param("keyword", "롱소").param("sort", "LATEST").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].listingId").value(hasItem(listingId.intValue())));

        charge(buyer, 5_000);
        String key = UUID.randomUUID().toString();

        String first = purchase(buyer, listingId, key)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPrice").value(3_000))
                .andExpect(jsonPath("$.balanceAfter").value(2_000))
                .andExpect(jsonPath("$.replayed").value(false))
                .andReturn().getResponse().getContentAsString();
        String firstPurchasedAt = objectMapper.readTree(first).get("purchasedAt").asText();

        // 네트워크 오류로 같은 요청을 다시 보낸 상황 → 결제 없이 처음 결과 (시각까지 똑같이)
        purchase(buyer, listingId, key)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balanceAfter").value(2_000))
                .andExpect(jsonPath("$.purchasedAt").value(firstPurchasedAt))
                .andExpect(jsonPath("$.replayed").value(true));

        mockMvc.perform(buyer.authorize(get("/api/wallet"))).andExpect(jsonPath("$.balance").value(2_000));
        mockMvc.perform(seller.authorize(get("/api/wallet"))).andExpect(jsonPath("$.balance").value(3_000));
        mockMvc.perform(buyer.authorize(get("/api/inventory")))
                .andExpect(jsonPath("$[?(@.itemName == '롱소드')].quantity").value(hasItem(2)));

        // 다른 키로 또 사려고 하면 이미 팔린 매물
        purchase(buyer, listingId, UUID.randomUUID().toString())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MARKET_002"));

        assertLedgerIsConsistent();
    }

    @Test
    @DisplayName("구매 실패 케이스: 내 매물 / 헤더 없음 / 잔액 부족 / 키 재사용")
    void purchaseFailures() throws Exception {
        LoggedInUser seller = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        LoggedInUser buyer = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        Long potionId = fixtures.itemId("포션");
        Long first = register(seller, potionId, 2, 400).andReturnListingId();
        Long second = register(seller, potionId, 2, 400).andReturnListingId();

        purchase(seller, first, UUID.randomUUID().toString())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRADE_001"));

        mockMvc.perform(buyer.authorize(post("/api/listings/{id}/purchase", first)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        purchase(buyer, first, UUID.randomUUID().toString())   // 잔액 0
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WALLET_001"));
        mockMvc.perform(get("/api/listings/{id}", first)).andExpect(jsonPath("$.status").value("ON_SALE"));

        charge(buyer, 10_000);
        String key = UUID.randomUUID().toString();
        purchase(buyer, first, key).andExpect(status().isOk());
        purchase(buyer, second, key)                             // 같은 키를 다른 매물에
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRADE_002"));

        assertLedgerIsConsistent();
    }

    @Test
    @DisplayName("가진 것보다 많이 등록할 수 없고, 취소하면 맡긴 아이템이 돌아온다. 남의 매물은 취소 불가")
    void registerAndCancel() throws Exception {
        LoggedInUser seller = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        LoggedInUser stranger = ApiTestClient.signupAndLogin(mockMvc, objectMapper);
        Long potionId = fixtures.itemId("포션");

        register(seller, potionId, 11, 500)                     // 포션은 10개뿐
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVENTORY_001"));

        Long listingId = register(seller, potionId, 5, 500).andReturnListingId();
        mockMvc.perform(seller.authorize(get("/api/inventory")))
                .andExpect(jsonPath("$[?(@.itemName == '포션')].quantity").value(hasItem(5)));
        mockMvc.perform(seller.authorize(get("/api/listings/me")))
                .andExpect(jsonPath("$.content[*].listingId").value(hasItem(listingId.intValue())));

        mockMvc.perform(stranger.authorize(post("/api/listings/{id}/cancel", listingId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MARKET_003"));

        mockMvc.perform(seller.authorize(post("/api/listings/{id}/cancel", listingId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
        mockMvc.perform(seller.authorize(get("/api/inventory")))
                .andExpect(jsonPath("$[?(@.itemName == '포션')].quantity").value(hasItem(10)));

        mockMvc.perform(seller.authorize(post("/api/listings/{id}/cancel", listingId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MARKET_002"));

        assertLedgerIsConsistent();
    }

    private ListingResult register(LoggedInUser seller, Long itemId, int quantity, long price) throws Exception {
        return new ListingResult(mockMvc.perform(seller.authorize(post("/api/listings"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(objectMapper, Map.of("itemId", itemId, "quantity", quantity, "price", price)))));
    }

    private void charge(LoggedInUser user, long amount) throws Exception {
        mockMvc.perform(user.authorize(post("/api/wallet/charge"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(objectMapper, Map.of("amount", amount))))
                .andExpect(status().isOk());
    }

    private ResultActions purchase(LoggedInUser buyer, Long listingId, String idempotencyKey) throws Exception {
        return mockMvc.perform(buyer.authorize(post("/api/listings/{id}/purchase", listingId))
                .header("Idempotency-Key", idempotencyKey));
    }

    /** 등록 응답에서 listingId를 꺼내기 위한 작은 래퍼 */
    private final class ListingResult {

        private final ResultActions actions;

        private ListingResult(ResultActions actions) {
            this.actions = actions;
        }

        ListingResult andExpect(org.springframework.test.web.servlet.ResultMatcher matcher) throws Exception {
            actions.andExpect(matcher);
            return this;
        }

        Long andReturnListingId() throws Exception {
            actions.andExpect(status().isCreated());
            return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString())
                    .get("listingId").asLong();
        }
    }
}
