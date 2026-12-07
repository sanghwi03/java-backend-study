package io.github.sanghwi03.itemexchange.dev;

import io.github.sanghwi03.itemexchange.auth.api.dto.SignupRequest;
import io.github.sanghwi03.itemexchange.auth.application.AuthService;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingCreateRequest;
import io.github.sanghwi03.itemexchange.market.application.MarketService;
import io.github.sanghwi03.itemexchange.trade.application.PurchaseFacade;
import io.github.sanghwi03.itemexchange.user.domain.User;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import io.github.sanghwi03.itemexchange.wallet.application.WalletService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * dev 프로필 전용 데모 데이터. 서버를 켜자마자 Swagger에서 거래소·랭킹이 비어 있지 않도록 채운다.
 *
 * - 봇 5명 가입(시작 아이템 자동 지급) → 지갑 충전 → 매물 등록 → 몇 건 구매(→ 랭킹 점수 생김)
 * - 봇 비밀번호는 매번 무작위라 봇으로는 로그인할 수 없다. 직접 회원가입해서 써 보면 된다.
 * - 운영자 API를 눌러 보고 싶으면 콘솔에 찍히는 개발용 관리자 계정을 쓴다. (실행할 때마다 비밀번호가 바뀜)
 *
 * 테스트 소스에 있으므로 운영 jar에는 들어가지 않는다.
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
class DevDataInitializer implements ApplicationRunner {

    private static final List<String> BOT_NICKNAMES = List.of("상인봇", "용사봇", "마법사봇", "궁수봇", "도적봇");
    private static final String ADMIN_EMAIL = "admin@dev.local";

    private final AuthService authService;
    private final WalletService walletService;
    private final InventoryService inventoryService;
    private final MarketService marketService;
    private final PurchaseFacade purchaseFacade;
    private final ItemRepository itemRepository;
    private final UserRepository userRepository;

    @Override
    public void run(ApplicationArguments args) {
        List<Long> bots = new ArrayList<>();
        for (int i = 0; i < BOT_NICKNAMES.size(); i++) {
            Long botId = authService.signup(new SignupRequest(
                    "bot" + (i + 1) + "@bots.local", randomPassword(), BOT_NICKNAMES.get(i))).userId();
            walletService.charge(botId, 50_000L * (i + 1));
            bots.add(botId);
        }
        Long merchant = bots.get(0);
        inventoryService.grant(merchant, itemId("엘릭서"), 5);
        inventoryService.grant(merchant, itemId("드래곤 슬레이어"), 1);

        Long potions = register(merchant, "포션", 5, 450);
        Long elixirs = register(merchant, "엘릭서", 2, 4_800);
        Long longsword = register(merchant, "롱소드", 1, 3_000);
        Long shields = register(bots.get(1), "가죽 방패", 2, 700);
        Long wizardPotions = register(bots.get(2), "포션", 3, 520);
        register(merchant, "엘릭서", 3, 5_200);              // 판매 중으로 남겨 둘 매물들
        register(merchant, "드래곤 슬레이어", 1, 150_000);
        register(bots.get(3), "롱소드", 1, 3_500);
        register(bots.get(4), "포션", 4, 480);

        buy(bots.get(1), elixirs);         // 용사봇: 엘릭서 2개 9,600
        buy(bots.get(2), longsword);       // 마법사봇: 롱소드 3,000
        buy(bots.get(3), potions);         // 궁수봇: 포션 5개 2,250
        buy(bots.get(4), shields);         // 도적봇: 가죽 방패 2개 1,400
        buy(merchant, wizardPotions);      // 상인봇: 포션 3개 1,560

        String adminPassword = createAdmin();
        log.info("""

                ==================== [dev] 데모 데이터 준비 완료 ====================
                 Swagger UI : http://localhost:8080/swagger-ui.html
                 봇 {}명 · 매물 9개(그중 5개 거래 완료) · 랭킹 점수 반영됨
                 개발용 관리자 : {} / {}  (실행할 때마다 바뀜, H2 메모리 DB 전용)
                =====================================================================""",
                bots.size(), ADMIN_EMAIL, adminPassword);
    }

    private String createAdmin() {
        String password = randomPassword();
        Long adminId = authService.signup(new SignupRequest(ADMIN_EMAIL, password, "운영자")).userId();
        User admin = userRepository.findById(adminId).orElseThrow();
        admin.promoteToAdmin();
        userRepository.save(admin);
        return password;
    }

    private Long register(Long sellerId, String itemName, int quantity, long price) {
        return marketService.register(sellerId, new ListingCreateRequest(itemId(itemName), quantity, price))
                .listingId();
    }

    private void buy(Long buyerId, Long listingId) {
        purchaseFacade.purchase(buyerId, listingId, UUID.randomUUID().toString());
    }

    private Long itemId(String name) {
        return itemRepository.findByName(name).orElseThrow().getId();
    }

    private static String randomPassword() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
