package io.github.sanghwi03.itemexchange.user.domain;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    boolean existsByNickname(String nickname);

    Optional<User> findByEmail(String email);

    /**
     * 잔액이 충분할 때만 차감한다. (조건부 UPDATE 한 줄 = 확인과 차감이 원자적으로 일어남)
     * @return 1이면 성공, 0이면 잔액 부족(또는 회원 없음)
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update User u
               set u.walletBalance = u.walletBalance - :amount, u.updatedAt = :now
             where u.id = :userId and u.walletBalance >= :amount
            """)
    int debitIfSufficient(@Param("userId") Long userId, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update User u
               set u.walletBalance = u.walletBalance + :amount, u.updatedAt = :now
             where u.id = :userId
            """)
    int credit(@Param("userId") Long userId, @Param("amount") long amount, @Param("now") LocalDateTime now);

    /** 엔티티 캐시(영속성 컨텍스트)를 거치지 않고 DB의 현재 잔액을 바로 읽는다. */
    @Query("select u.walletBalance from User u where u.id = :userId")
    Optional<Long> findBalanceById(@Param("userId") Long userId);

    default long getBalance(Long userId) {
        return findBalanceById(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
