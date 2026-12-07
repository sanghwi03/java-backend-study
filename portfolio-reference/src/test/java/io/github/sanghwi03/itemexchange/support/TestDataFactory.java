package io.github.sanghwi03.itemexchange.support;

import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import io.github.sanghwi03.itemexchange.market.api.dto.ListingCreateRequest;
import io.github.sanghwi03.itemexchange.market.application.MarketService;
import io.github.sanghwi03.itemexchange.user.domain.User;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import io.github.sanghwi03.itemexchange.wallet.application.WalletService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.annotation.Transactional;

/**
 * 테스트 데이터 생성기. 서비스 계층을 그대로 써서 만들기 때문에 원장 기록도 정상적으로 남는다.
 * (비밀번호 해시 계산이 느려서, 동시성 테스트용 유저 100명은 HTTP 가입 대신 여기서 바로 만든다)
 */
@TestComponent
public class TestDataFactory {

    private static final AtomicLong SEQUENCE = new AtomicLong();
    /** 테스트 전용 더미 해시 (이 해시로는 로그인할 수 없다) */
    private static final String UNUSABLE_PASSWORD_HASH = "{noop}not-for-login";

    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final InventoryService inventoryService;
    private final WalletService walletService;
    private final MarketService marketService;

    public TestDataFactory(UserRepository userRepository, ItemRepository itemRepository,
                           InventoryService inventoryService, WalletService walletService,
                           MarketService marketService) {
        this.userRepository = userRepository;
        this.itemRepository = itemRepository;
        this.inventoryService = inventoryService;
        this.walletService = walletService;
        this.marketService = marketService;
    }

    @Transactional
    public User createUser(String prefix) {
        long n = SEQUENCE.incrementAndGet();
        String unique = UUID.randomUUID().toString().substring(0, 8);
        return userRepository.save(User.create(
                prefix + "-" + n + "-" + unique + "@test.local", UNUSABLE_PASSWORD_HASH,
                (prefix + n + unique).substring(0, Math.min(30, (prefix + n + unique).length()))));
    }

    public User createUserWithBalance(String prefix, long balance) {
        User user = createUser(prefix);
        if (balance > 0) {
            walletService.charge(user.getId(), balance);
        }
        return user;
    }

    public Long itemId(String itemName) {
        return itemRepository.findByName(itemName).orElseThrow().getId();
    }

    public void grantItem(Long userId, String itemName, int quantity) {
        inventoryService.grant(userId, itemId(itemName), quantity);
    }

    /** 판매자에게 아이템을 지급하고 바로 매물로 등록한다. */
    public Long createListing(Long sellerId, String itemName, int quantity, long price) {
        grantItem(sellerId, itemName, quantity);
        return marketService.register(sellerId, new ListingCreateRequest(itemId(itemName), quantity, price))
                .listingId();
    }
}
