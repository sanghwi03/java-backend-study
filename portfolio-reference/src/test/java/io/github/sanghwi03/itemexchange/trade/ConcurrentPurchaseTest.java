package io.github.sanghwi03.itemexchange.trade;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.global.lock.ListingLockStrategy;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.inventory.api.dto.InventoryItemResponse;
import io.github.sanghwi03.itemexchange.market.application.MarketFacade;
import io.github.sanghwi03.itemexchange.market.domain.ListingStatus;
import io.github.sanghwi03.itemexchange.market.domain.MarketListingRepository;
import io.github.sanghwi03.itemexchange.support.IntegrationTestSupport;
import io.github.sanghwi03.itemexchange.trade.api.dto.PurchaseResponse;
import io.github.sanghwi03.itemexchange.trade.application.PurchaseFacade;
import io.github.sanghwi03.itemexchange.user.domain.User;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 포트폴리오 핵심 ①: 동시성 제어.
 * 같은 시나리오를 DB 비관적 락(PESSIMISTIC)과 Redis 분산 락(REDIS)으로 각각 돌려서 둘 다 통과하는지 확인한다.
 */
@Slf4j
@DisplayName("3단계: 동시 구매 — 초과 판매 0건")
class ConcurrentPurchaseTest extends IntegrationTestSupport {

    private static final long LONGSWORD_PRICE = 3_200;

    @Autowired
    private PurchaseFacade purchaseFacade;

    @Autowired
    private MarketFacade marketFacade;

    @Autowired
    private MarketListingRepository listingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InventoryService inventoryService;

    @ParameterizedTest(name = "[{0}] 매물 1개에 100명이 동시에 구매하면 1명만 성공")
    @EnumSource(ListingLockStrategy.class)
    void hundredBuyersOneListing(ListingLockStrategy strategy) throws Exception {
        User seller = fixtures.createUser("seller");
        Long listingId = fixtures.createListing(seller.getId(), "롱소드", 1, LONGSWORD_PRICE);
        List<User> buyers = IntStream.range(0, 100)
                .mapToObj(i -> fixtures.createUserWithBalance("buyer", 10_000))
                .toList();

        long startedAt = System.nanoTime();
        Outcome outcome = runConcurrently(buyers.size(), i -> purchaseFacade.purchase(
                buyers.get(i).getId(), listingId, UUID.randomUUID().toString(), strategy));
        long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;
        log.info("[{}] 100명 동시 구매: 성공={} 실패={} 소요={}ms", strategy, outcome.successes(),
                outcome.failures(), elapsedMillis);

        assertThat(outcome.unexpected()).isEmpty();
        assertThat(outcome.successes()).isEqualTo(1);
        assertThat(outcome.failures().keySet())
                .isSubsetOf(ErrorCode.LISTING_NOT_ON_SALE, ErrorCode.LOCK_ACQUISITION_FAILED);
        assertThat(listingRepository.findById(listingId).orElseThrow().getStatus()).isEqualTo(ListingStatus.SOLD);
        assertThat(userRepository.getBalance(seller.getId())).isEqualTo(LONGSWORD_PRICE);
        long chargedBuyers = buyers.stream()
                .filter(buyer -> userRepository.getBalance(buyer.getId()) == 10_000 - LONGSWORD_PRICE)
                .count();
        assertThat(chargedBuyers).isEqualTo(1);
        assertLedgerIsConsistent();
    }

    @ParameterizedTest(name = "[{0}] 같은 Idempotency-Key로 10번 동시에 보내도 결제는 1번")
    @EnumSource(ListingLockStrategy.class)
    void sameIdempotencyKeyIsChargedOnce(ListingLockStrategy strategy) throws Exception {
        User seller = fixtures.createUser("seller");
        Long listingId = fixtures.createListing(seller.getId(), "롱소드", 1, LONGSWORD_PRICE);
        User buyer = fixtures.createUserWithBalance("buyer", 10_000);
        String key = UUID.randomUUID().toString();
        List<PurchaseResponse> responses = new CopyOnWriteArrayList<>();

        Outcome outcome = runConcurrently(10, i -> {
            PurchaseResponse response = purchaseFacade.purchase(buyer.getId(), listingId, key, strategy);
            responses.add(response);
            return response;
        });

        assertThat(outcome.unexpected()).isEmpty();
        assertThat(outcome.successes()).isEqualTo(10);
        assertThat(responses).allMatch(r -> r.listingId().equals(listingId));
        assertThat(responses).filteredOn(r -> !r.replayed()).hasSize(1);
        assertThat(userRepository.getBalance(buyer.getId())).isEqualTo(10_000 - LONGSWORD_PRICE);
        assertLedgerIsConsistent();
    }

    @ParameterizedTest(name = "[{0}] 잔액 10,000으로 3,200짜리 10개를 동시에 사면 3개만 성공, 잔액은 음수가 되지 않는다")
    @EnumSource(ListingLockStrategy.class)
    void balanceNeverGoesNegative(ListingLockStrategy strategy) throws Exception {
        List<Long> listingIds = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            User seller = fixtures.createUser("seller");
            listingIds.add(fixtures.createListing(seller.getId(), "롱소드", 1, LONGSWORD_PRICE));
        }
        User buyer = fixtures.createUserWithBalance("buyer", 10_000);

        Outcome outcome = runConcurrently(listingIds.size(), i -> purchaseFacade.purchase(
                buyer.getId(), listingIds.get(i), UUID.randomUUID().toString(), strategy));

        assertThat(outcome.unexpected()).isEmpty();
        assertThat(outcome.successes()).isEqualTo(3);
        assertThat(outcome.failures()).containsEntry(ErrorCode.INSUFFICIENT_BALANCE, 7);
        assertThat(userRepository.getBalance(buyer.getId())).isEqualTo(10_000 - 3 * LONGSWORD_PRICE);
        assertThat(inventoryService.getInventory(buyer.getId()))
                .filteredOn(item -> item.itemName().equals("롱소드"))
                .extracting(InventoryItemResponse::quantity)
                .containsExactly(3);
        assertLedgerIsConsistent();
    }

    @ParameterizedTest(name = "[{0}] 판매자의 취소와 10명의 구매가 동시에 몰려도 딱 하나만 성공")
    @EnumSource(ListingLockStrategy.class)
    void cancelRacesWithPurchases(ListingLockStrategy strategy) throws Exception {
        User seller = fixtures.createUser("seller");
        Long listingId = fixtures.createListing(seller.getId(), "롱소드", 1, LONGSWORD_PRICE);
        List<User> buyers = IntStream.range(0, 10)
                .mapToObj(i -> fixtures.createUserWithBalance("buyer", 10_000))
                .toList();

        Outcome outcome = runConcurrently(11, i -> i == 0
                ? marketFacade.cancel(seller.getId(), listingId, strategy)
                : purchaseFacade.purchase(buyers.get(i - 1).getId(), listingId, UUID.randomUUID().toString(),
                        strategy));

        assertThat(outcome.unexpected()).isEmpty();
        assertThat(outcome.successes()).isEqualTo(1);
        ListingStatus finalStatus = listingRepository.findById(listingId).orElseThrow().getStatus();
        assertThat(finalStatus).isIn(ListingStatus.SOLD, ListingStatus.CANCELED);
        log.info("[{}] 취소 vs 구매 경쟁 결과: {}", strategy, finalStatus);
        assertLedgerIsConsistent();   // 어느 쪽이 이기든 아이템이 복제되거나 사라지지 않는다
    }

    // ----------------------------------------------------------------------------------------------

    record Outcome(int successes, Map<ErrorCode, Integer> failures, List<Throwable> unexpected) {
    }

    /** count개의 작업을 스레드 count개로 "동시에 출발"시킨다. (CountDownLatch를 출발 신호로 사용) */
    private Outcome runConcurrently(int count, IntFunction<Object> task) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(count);
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(count);
        AtomicInteger successes = new AtomicInteger();
        Map<ErrorCode, AtomicInteger> failures = new ConcurrentHashMap<>();
        List<Throwable> unexpected = new CopyOnWriteArrayList<>();

        for (int i = 0; i < count; i++) {
            int index = i;
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    task.apply(index);
                    successes.incrementAndGet();
                } catch (BusinessException e) {
                    failures.computeIfAbsent(e.getErrorCode(), code -> new AtomicInteger()).incrementAndGet();
                } catch (Throwable t) {
                    unexpected.add(t);
                } finally {
                    done.countDown();
                }
            });
        }
        ready.await();
        start.countDown();
        boolean finished = done.await(60, TimeUnit.SECONDS);
        executor.shutdownNow();
        assertThat(finished).as("60초 안에 모든 요청이 끝나야 한다").isTrue();
        unexpected.forEach(t -> log.error("예상하지 못한 예외", t));

        Map<ErrorCode, Integer> failureCounts = new ConcurrentHashMap<>();
        failures.forEach((code, n) -> failureCounts.put(code, n.get()));
        return new Outcome(successes.get(), failureCounts, unexpected);
    }
}
