package io.github.sanghwi03.itemexchange.inventory.application;

import io.github.sanghwi03.itemexchange.inventory.api.dto.InventoryItemResponse;
import io.github.sanghwi03.itemexchange.inventory.domain.UserItem;
import io.github.sanghwi03.itemexchange.inventory.domain.UserItemRepository;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLog;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLogRepository;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final UserItemRepository userItemRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final TradeLogRepository tradeLogRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<InventoryItemResponse> getInventory(Long userId) {
        return userItemRepository.findAllWithItemByUserId(userId).stream()
                .map(InventoryItemResponse::from)
                .toList();
    }

    /**
     * 아이템을 지급하고 원장에 GRANT 한 줄을 남긴다. (가입 선물, 운영 지급 등)
     */
    @Transactional
    public void grant(Long userId, Long itemId, int quantity) {
        LocalDateTime now = LocalDateTime.now(clock);
        itemRepository.getByIdOrThrow(itemId);
        addItems(userId, itemId, quantity, now);
        tradeLogRepository.save(TradeLog.grant(userId, itemId, quantity, userRepository.getBalance(userId), now));
    }

    /**
     * 인벤토리 칸(user, item)이 없으면 빈 칸(수량 0)을 미리 만들어 둔다.
     * 구매 트랜잭션 "밖"에서 호출해서, 트랜잭션 안에서는 UPDATE 한 줄로 끝나게 한다.
     * 동시에 두 요청이 칸을 만들면 한쪽은 UNIQUE 위반 → 호출한 쪽에서 무시하면 된다(이미 만들어졌다는 뜻).
     */
    @Transactional
    public void ensureSlot(Long userId, Long itemId) {
        if (!userItemRepository.existsByUser_IdAndItem_Id(userId, itemId)) {
            userItemRepository.saveAndFlush(UserItem.of(
                    userRepository.getReferenceById(userId), itemRepository.getReferenceById(itemId), 0));
        }
    }

    /** 호출하는 쪽의 트랜잭션 안에서 실행된다. (원장 기록은 호출한 쪽 책임) */
    @Transactional
    public void addItems(Long userId, Long itemId, int quantity, LocalDateTime now) {
        int updated = userItemRepository.increase(userId, itemId, quantity, now);
        if (updated == 0) {
            userItemRepository.save(UserItem.of(
                    userRepository.getReferenceById(userId), itemRepository.getReferenceById(itemId), quantity));
        }
    }
}
