package io.github.sanghwi03.itemexchange.trade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 거래 원장(ledger). 자산이 움직일 때마다 한 줄씩 INSERT만 한다. (@Immutable: 수정 금지)
 *
 * 한 줄 = "한 유저의 돈/아이템이 얼마나 변했나"(부호 있는 변화량).
 * 그래서 검증이 단순해진다.
 *   - 유저 잔액      == SUM(amount_delta)                 (그 유저의 모든 줄)
 *   - 유저 아이템 수 == SUM(quantity_delta)               (그 유저 + 그 아이템의 모든 줄)
 * 구매 1건 = 구매자 PURCHASE 줄 + 판매자 SALE 줄 (복식부기의 차변/대변)
 */
@Getter
@Entity
@Immutable
@Table(name = "trade_logs")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TradeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TradeType type;

    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "listing_id")
    private Long listingId;

    @Column(name = "counterparty_id")
    private Long counterpartyId;

    @Column(name = "amount_delta", nullable = false)
    private long amountDelta;

    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;

    @Column(name = "balance_after", nullable = false)
    private long balanceAfter;

    @Column(name = "idempotency_key", length = 64)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    private TradeLog(Long userId, TradeType type, Long itemId, Long listingId, Long counterpartyId,
                     long amountDelta, int quantityDelta, long balanceAfter, String idempotencyKey,
                     LocalDateTime createdAt) {
        this.userId = userId;
        this.type = type;
        this.itemId = itemId;
        this.listingId = listingId;
        this.counterpartyId = counterpartyId;
        this.amountDelta = amountDelta;
        this.quantityDelta = quantityDelta;
        this.balanceAfter = balanceAfter;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
    }

    public static TradeLog charge(Long userId, long amount, long balanceAfter, LocalDateTime now) {
        return new TradeLog(userId, TradeType.CHARGE, null, null, null, amount, 0, balanceAfter, null, now);
    }

    public static TradeLog grant(Long userId, Long itemId, int quantity, long balanceAfter, LocalDateTime now) {
        return new TradeLog(userId, TradeType.GRANT, itemId, null, null, 0, quantity, balanceAfter, null, now);
    }

    public static TradeLog list(Long sellerId, Long itemId, Long listingId, int quantity, long balanceAfter,
                                LocalDateTime now) {
        return new TradeLog(sellerId, TradeType.LIST, itemId, listingId, null, 0, -quantity, balanceAfter, null, now);
    }

    public static TradeLog cancel(Long sellerId, Long itemId, Long listingId, int quantity, long balanceAfter,
                                  LocalDateTime now) {
        return new TradeLog(sellerId, TradeType.CANCEL, itemId, listingId, null, 0, quantity, balanceAfter, null, now);
    }

    public static TradeLog purchase(Long buyerId, Long sellerId, Long itemId, Long listingId, int quantity,
                                    long totalPrice, long balanceAfter, String idempotencyKey, LocalDateTime now) {
        return new TradeLog(buyerId, TradeType.PURCHASE, itemId, listingId, sellerId,
                -totalPrice, quantity, balanceAfter, idempotencyKey, now);
    }

    public static TradeLog sale(Long sellerId, Long buyerId, Long itemId, Long listingId,
                                long totalPrice, long balanceAfter, LocalDateTime now) {
        return new TradeLog(sellerId, TradeType.SALE, itemId, listingId, buyerId,
                totalPrice, 0, balanceAfter, null, now);
    }
}
