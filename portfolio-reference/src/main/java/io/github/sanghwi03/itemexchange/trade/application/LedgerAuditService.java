package io.github.sanghwi03.itemexchange.trade.application;

import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditReport.BalanceMismatch;
import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditReport.InventoryMismatch;
import io.github.sanghwi03.itemexchange.trade.application.LedgerAuditReport.ItemSupplyMismatch;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * "원장 합계 = 현재 상태" 인지 SQL로 검사한다. (불변식 검증)
 * 운영에서는 매일 배치로 돌리고, 불일치가 나오면 알람을 보내는 용도. 테스트에서도 매번 호출한다.
 *
 * REPEATABLE_READ: 여러 쿼리를 같은 시점의 스냅샷으로 읽어서, 검사 도중 들어온 거래 때문에 틀리게 보이지 않게 한다.
 */
@Service
@RequiredArgsConstructor
public class LedgerAuditService {

    private final JdbcClient jdbcClient;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public LedgerAuditReport audit() {
        List<BalanceMismatch> balances = jdbcClient.sql("""
                        SELECT u.id AS user_id,
                               u.wallet_balance AS wallet_balance,
                               COALESCE(SUM(t.amount_delta), 0) AS ledger_balance
                          FROM users u
                          LEFT JOIN trade_logs t ON t.user_id = u.id
                         GROUP BY u.id, u.wallet_balance
                        HAVING u.wallet_balance <> COALESCE(SUM(t.amount_delta), 0)
                        """)
                .query(BalanceMismatch.class)
                .list();

        List<InventoryMismatch> inventories = new ArrayList<>(jdbcClient.sql("""
                        SELECT ui.user_id AS user_id,
                               ui.item_id AS item_id,
                               ui.quantity AS inventory_quantity,
                               COALESCE(l.qty, 0) AS ledger_quantity
                          FROM user_items ui
                          LEFT JOIN (SELECT user_id, item_id, SUM(quantity_delta) AS qty
                                       FROM trade_logs
                                      WHERE item_id IS NOT NULL
                                      GROUP BY user_id, item_id) l
                            ON l.user_id = ui.user_id AND l.item_id = ui.item_id
                         WHERE ui.quantity <> COALESCE(l.qty, 0)
                        """)
                .query(InventoryMismatch.class)
                .list());
        // 원장에는 있는데 인벤토리 칸이 아예 없는 경우
        inventories.addAll(jdbcClient.sql("""
                        SELECT l.user_id AS user_id,
                               l.item_id AS item_id,
                               0 AS inventory_quantity,
                               l.qty AS ledger_quantity
                          FROM (SELECT user_id, item_id, SUM(quantity_delta) AS qty
                                  FROM trade_logs
                                 WHERE item_id IS NOT NULL
                                 GROUP BY user_id, item_id) l
                          LEFT JOIN user_items ui ON ui.user_id = l.user_id AND ui.item_id = l.item_id
                         WHERE ui.id IS NULL AND l.qty <> 0
                        """)
                .query(InventoryMismatch.class)
                .list());

        // 팔린 매물에는 반드시 원장 2줄(PURCHASE + SALE)이 있어야 한다
        List<Long> soldListings = jdbcClient.sql("""
                        SELECT ml.id
                          FROM market_listings ml
                         WHERE ml.status = 'SOLD'
                           AND (SELECT COUNT(*)
                                  FROM trade_logs t
                                 WHERE t.listing_id = ml.id AND t.type IN ('PURCHASE', 'SALE')) <> 2
                        """)
                .query(Long.class)
                .list();

        // 아이템은 GRANT로만 세상에 생긴다 → 지급 총량 = 인벤토리 총합 + 판매 중 매물에 맡겨진 수량
        List<ItemSupplyMismatch> supplies = jdbcClient.sql("""
                        SELECT i.id AS item_id,
                               (SELECT COALESCE(SUM(t.quantity_delta), 0)
                                  FROM trade_logs t WHERE t.item_id = i.id AND t.type = 'GRANT') AS granted,
                               (SELECT COALESCE(SUM(ui.quantity), 0)
                                  FROM user_items ui WHERE ui.item_id = i.id) AS in_inventories,
                               (SELECT COALESCE(SUM(ml.quantity), 0)
                                  FROM market_listings ml WHERE ml.item_id = i.id AND ml.status = 'ON_SALE') AS in_escrow
                          FROM items i
                        """)
                .query(ItemSupplyMismatch.class)
                .list()
                .stream()
                .filter(s -> s.granted() != s.inInventories() + s.inEscrow())
                .toList();

        return LedgerAuditReport.of(balances, inventories, soldListings, supplies);
    }
}
