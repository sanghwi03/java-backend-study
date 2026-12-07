package io.github.sanghwi03.itemexchange.trade.domain;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TradeLogRepository extends JpaRepository<TradeLog, Long> {

    Optional<TradeLog> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    Page<TradeLog> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

    /**
     * 기간 안의 거래액(PURCHASE·SALE 금액의 절댓값)을 유저별로 합산한다.
     * - Redis 랭킹이 날아갔을 때 원본(DB)에서 다시 만드는 데 쓴다.
     * - "DB로 직접 랭킹 조회" 버전(부하 테스트 비교용)도 이 쿼리를 쓴다.
     */
    @Query("""
            select new io.github.sanghwi03.itemexchange.trade.domain.UserScore(t.userId, sum(abs(t.amountDelta)))
              from TradeLog t
             where t.type in :types
               and t.createdAt >= :from and t.createdAt < :to
             group by t.userId
             order by sum(abs(t.amountDelta)) desc, t.userId asc
            """)
    List<UserScore> sumScores(@Param("types") Collection<TradeType> types,
                              @Param("from") LocalDateTime from,
                              @Param("to") LocalDateTime to,
                              Pageable pageable);
}
