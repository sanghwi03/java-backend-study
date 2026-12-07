package io.github.sanghwi03.itemexchange.user.domain;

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
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 회원 + 지갑 잔액.
 *
 * walletBalance는 엔티티의 setter로 바꾸지 않는다.
 * 항상 UserRepository의 조건부 UPDATE(debitIfSufficient/credit)로만 바꾼다.
 *  → "읽고 → 자바에서 빼고 → 저장" 방식은 동시에 두 요청이 오면 한쪽 변경이 사라진다(Lost Update).
 *
 * @DynamicUpdate: 엔티티를 수정할 때 바뀐 컬럼만 UPDATE 한다.
 *  → 메모리에 있던 옛 잔액 값이 다른 필드 수정과 함께 DB에 덮어써지는 사고를 막는다.
 */
@Getter
@Entity
@DynamicUpdate
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA는 기본 생성자가 필요하다. 외부에서는 못 쓰게 protected.
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 30, unique = true)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "wallet_balance", nullable = false)
    private long walletBalance;

    private User(String email, String passwordHash, String nickname) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.role = Role.USER;
        this.walletBalance = 0L;
    }

    public static User create(String email, String passwordHash, String nickname) {
        return new User(email, passwordHash, nickname);
    }

    public void promoteToAdmin() {
        this.role = Role.ADMIN;
    }
}
