package io.github.sanghwi03.itemexchange.ranking.application;

import io.github.sanghwi03.itemexchange.trade.application.TradeCompletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 구매 트랜잭션이 "커밋된 뒤에만" 랭킹 점수를 올린다.
 * - 트랜잭션 안에서 바로 Redis에 반영하면, 나중에 롤백돼도 Redis 점수는 그대로 남는다(유령 점수).
 * - 반영에 실패해도 구매는 이미 성공이다. 누락분은 RankingScheduler의 재구축이 원장 기준으로 메운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RankingEventListener {

    private final RankingService rankingService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTradeCompleted(TradeCompletedEvent event) {
        try {
            rankingService.addTradeScore(event);
        } catch (RuntimeException e) {
            log.warn("랭킹 반영 실패 → 다음 재구축 때 원장 기준으로 복구됩니다. event={}", event, e);
        }
    }
}
