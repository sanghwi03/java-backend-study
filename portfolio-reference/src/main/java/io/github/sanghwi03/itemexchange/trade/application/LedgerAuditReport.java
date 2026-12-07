package io.github.sanghwi03.itemexchange.trade.application;

import java.util.List;

/**
 * 원장 대사(對査) 결과. 모든 목록이 비어 있으면 healthy = true.
 */
public record LedgerAuditReport(
        boolean healthy,
        List<BalanceMismatch> balanceMismatches,
        List<InventoryMismatch> inventoryMismatches,
        List<Long> soldListingsWithoutLedger,
        List<ItemSupplyMismatch> itemSupplyMismatches
) {

    /** 지갑 잔액 ≠ 원장 금액 합계 */
    public record BalanceMismatch(Long userId, long walletBalance, long ledgerBalance) {
    }

    /** 인벤토리 수량 ≠ 원장 수량 합계 */
    public record InventoryMismatch(Long userId, Long itemId, long inventoryQuantity, long ledgerQuantity) {
    }

    /** 아이템 총량 보존: 지급된 총량 ≠ (모든 인벤토리 + 판매 중 매물에 맡겨진 수량) */
    public record ItemSupplyMismatch(Long itemId, long granted, long inInventories, long inEscrow) {
    }

    public static LedgerAuditReport of(List<BalanceMismatch> balances, List<InventoryMismatch> inventories,
                                       List<Long> soldListings, List<ItemSupplyMismatch> supplies) {
        boolean healthy = balances.isEmpty() && inventories.isEmpty() && soldListings.isEmpty() && supplies.isEmpty();
        return new LedgerAuditReport(healthy, balances, inventories, soldListings, supplies);
    }
}
