package io.github.sanghwi03.itemexchange.item.domain;

import io.github.sanghwi03.itemexchange.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 아이템 마스터(기준 정보). "롱소드라는 아이템 종류"이지, 누가 가진 롱소드 한 자루가 아니다. */
@Getter
@Entity
@Table(name = "items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ItemGrade grade;

    @Column(name = "base_price", nullable = false)
    private long basePrice;

    private Item(String name, ItemGrade grade, long basePrice) {
        this.name = name;
        this.grade = grade;
        this.basePrice = basePrice;
    }

    public static Item create(String name, ItemGrade grade, long basePrice) {
        return new Item(name, grade, basePrice);
    }
}
