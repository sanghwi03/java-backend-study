package io.github.sanghwi03.itemexchange.inventory.domain;

import io.github.sanghwi03.itemexchange.global.common.BaseTimeEntity;
import io.github.sanghwi03.itemexchange.item.domain.Item;
import io.github.sanghwi03.itemexchange.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 인벤토리 한 칸: "누가(user) 어떤 아이템(item)을 몇 개(quantity) 가졌나".
 * (user, item) 조합은 한 줄만 존재한다(UNIQUE). 수량은 조건부 UPDATE로만 바꾼다.
 */
@Getter
@Entity
@Table(name = "user_items",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_items_user_item", columnNames = {"user_id", "item_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserItem extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY: 인벤토리만 볼 때는 유저 정보를 같이 가져오지 않는다. (필요할 때 fetch join)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(nullable = false)
    private int quantity;

    private UserItem(User user, Item item, int quantity) {
        this.user = user;
        this.item = item;
        this.quantity = quantity;
    }

    public static UserItem of(User user, Item item, int quantity) {
        return new UserItem(user, item, quantity);
    }
}
