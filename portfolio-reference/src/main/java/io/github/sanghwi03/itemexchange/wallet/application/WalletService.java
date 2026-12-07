package io.github.sanghwi03.itemexchange.wallet.application;

import io.github.sanghwi03.itemexchange.global.common.PageResponse;
import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLog;
import io.github.sanghwi03.itemexchange.trade.domain.TradeLogRepository;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import io.github.sanghwi03.itemexchange.wallet.api.dto.TradeLogResponse;
import io.github.sanghwi03.itemexchange.wallet.api.dto.WalletResponse;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WalletService {

    private final UserRepository userRepository;
    private final TradeLogRepository tradeLogRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long userId) {
        return new WalletResponse(userRepository.getBalance(userId));
    }

    /**
     * 테스트용 충전. (실제 결제 연동은 하지 않음)
     * 잔액 증가 + 원장 CHARGE 기록을 한 트랜잭션으로 묶는다 → 둘 중 하나만 반영되는 일이 없다.
     */
    @Transactional
    public WalletResponse charge(Long userId, long amount) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (userRepository.credit(userId, amount, now) == 0) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        long balance = userRepository.getBalance(userId);
        tradeLogRepository.save(TradeLog.charge(userId, amount, balance, now));
        return new WalletResponse(balance);
    }

    @Transactional(readOnly = true)
    public PageResponse<TradeLogResponse> getLogs(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100));
        return PageResponse.from(tradeLogRepository.findByUserIdOrderByIdDesc(userId, pageRequest)
                .map(TradeLogResponse::from));
    }
}
