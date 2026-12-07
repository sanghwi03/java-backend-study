package io.github.sanghwi03.itemexchange.market.domain;

import io.github.sanghwi03.itemexchange.global.common.BaseTimeEntity;
import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.item.domain.Item;
import io.github.sanghwi03.itemexchange.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 거래소에 올라온 매물. 등록 시점에 아이템은 판매자 인벤토리에서 빠져 여기 "맡겨진다"(에스크로).
 * 상태 변화: ON_SALE → SOLD(구매됨) 또는 CANCELED(취소). 한 번 끝난 매물은 다시 ON_SALE이 되지 않는다.
 */
@Getter
@Entity
@Table(name = "market_listings")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MarketListing extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(nullable = false)
    private int quantity;

    /** 개당 가격 */
    @Column(nullable = false)
    private long price;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ListingStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id")
    private User buyer;

    @Column(name = "sold_at")
    private LocalDateTime soldAt;

    /**
     * 낙관적 락 버전. 평소엔 비관적 락/분산 락이 순서를 지키지만,
     * 분산 락이 만료되는 등 예상 못한 동시 수정이 생기면 커밋 시점에 충돌을 감지한다. (최후 방어선)
     */
    @Version
    private long version;

    private MarketListing(User seller, Item item, int quantity, long price) {
        this.seller = seller;
        this.item = item;
        this.quantity = quantity;
        this.price = price;
        this.status = ListingStatus.ON_SALE;
    }

    public static MarketListing create(User seller, Item item, int quantity, long price) {
        return new MarketListing(seller, item, quantity, price);
    }

    public boolean isOnSale() {
        return status == ListingStatus.ON_SALE;
    }

    public boolean isOwnedBy(Long userId) {
        return seller.getId().equals(userId);   // 지연 로딩 프록시여도 id는 DB 조회 없이 꺼낼 수 있다
    }

    /** 총 가격 = 개당 가격 × 수량. 오버플로가 나면 조용히 틀리지 않고 예외가 나도록 multiplyExact 사용 */
    public long totalPrice() {
        return Math.multiplyExact(price, (long) quantity);
    }

    public void markSold(User buyer, LocalDateTime soldAt) {
        requireOnSale();
        this.status = ListingStatus.SOLD;
        this.buyer = buyer;
        this.soldAt = soldAt;
    }

    public void cancel() {
        requireOnSale();
        this.status = ListingStatus.CANCELED;
    }

    private void requireOnSale() {
        if (!isOnSale()) {
            throw new BusinessException(ErrorCode.LISTING_NOT_ON_SALE);
        }
    }
}
