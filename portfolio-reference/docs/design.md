# 설계 노트

## 1. 전체 구조

```mermaid
flowchart LR
    C["클라이언트<br/>Unity · Swagger · k6"] -->|"HTTP + JWT"| A["Spring Boot 서버<br/>(여러 대로 늘릴 수 있음)"]
    A -->|"JPA / JDBC"| M[("MySQL 8<br/>원본 데이터<br/>유저 · 인벤토리 · 매물 · 원장")]
    A -->|"Lettuce"| R[("Redis 7<br/>랭킹 ZSET · 분산 락 · Refresh Token")]
```

- **원본(진실)은 MySQL.** Redis에 있는 랭킹은 빠른 조회용 "사본"이라 날아가도 원장으로 다시 만든다.
- 서버는 상태를 들고 있지 않는다(stateless). 로그인 상태는 JWT, 공유해야 하는 것은 DB·Redis에 → 서버를 2대로 늘려도 그대로 동작.

## 2. 구매 한 건의 흐름

```mermaid
sequenceDiagram
    participant C as 클라이언트
    participant F as PurchaseFacade
    participant L as 매물 락
    participant S as PurchaseService<br/>(@Transactional)
    participant DB as MySQL
    participant E as RankingEventListener
    participant R as Redis

    C->>F: POST /api/listings/{id}/purchase<br/>Idempotency-Key
    F->>DB: 이 키로 이미 성공한 적 있나? → 있으면 그 결과 반환
    F->>DB: 매물 상태 (락 없이) → 이미 팔렸으면 바로 409
    F->>DB: 인벤토리 칸 미리 만들기 (트랜잭션 밖)
    F->>L: 매물 락 획득 (DB FOR UPDATE 또는 Redis SET NX)
    L->>S: 트랜잭션 시작
    S->>DB: 매물 다시 읽기 · 멱등키 다시 확인 · ON_SALE 확인
    S->>DB: 돈 이동 (조건부 UPDATE, 유저 id 작은 쪽부터)
    S->>DB: 인벤토리 +수량 · 매물 SOLD
    S->>DB: 원장 2줄 (구매자 PURCHASE, 판매자 SALE)
    S-->>L: 커밋
    S--)E: 커밋된 뒤에만 TradeCompletedEvent
    E->>R: ZINCRBY (구매자 · 판매자)
    L-->>F: 락 해제 (커밋 "뒤에")
    F-->>C: 200 replayed=false
```

**왜 Facade와 Service를 나눴나?** `@Transactional` 은 프록시(대리 객체)가 메서드 앞뒤에서 트랜잭션을 열고 닫는 방식이다.
Redis 락은 "트랜잭션이 커밋된 뒤에" 풀어야 하므로, 락을 잡는 쪽(Facade)은 트랜잭션 **밖**에, 트랜잭션은 **안쪽** Service 메서드에 둔다.
만약 트랜잭션 안에서 락을 풀면, 커밋 전 아주 짧은 틈에 다음 요청이 들어와 "아직 판매 중"인 옛 데이터를 읽는다.

## 3. 동시성: 어디서 무엇을 막나

| 위험 | 막는 장치 | 코드 |
| :--- | :--- | :--- |
| 같은 매물을 두 명이 산다 (초과 판매) | 매물 락 + 락 안에서 상태 재확인 | `ListingLockTemplate`, `PurchaseService` |
| 잔액이 음수가 된다 | `UPDATE ... WHERE wallet_balance >= :amount` + DB `CHECK` | `UserRepository.debitIfSufficient` |
| 가진 것보다 많이 등록한다 | `UPDATE ... WHERE quantity >= :q` + DB `CHECK` | `UserItemRepository.decreaseIfEnough` |
| 두 거래가 서로의 유저 행을 기다린다 (데드락) | 유저 행은 항상 **id 작은 쪽부터** 잠근다 | `PurchaseService.transferMoney` |
| 재시도로 두 번 결제된다 | `Idempotency-Key` + `UNIQUE(user_id, idempotency_key)`, 락 안에서 재확인 | `PurchaseFacade`, `V1__init_schema.sql` |
| 분산 락이 만료된 뒤 다른 요청이 같은 매물을 고친다 | `@Version` (낙관적 락) — 커밋 시점에 충돌 감지 | `MarketListing.version` |
| 남의 락을 내가 지운다 | 락 값에 내 토큰, "내 토큰일 때만 DEL" 을 Lua로 원자 실행 | `RedisDistributedLock` |

### 락 전략 비교 (`LISTING_LOCK_STRATEGY`)

| | PESSIMISTIC (DB 비관적 락) | REDIS (분산 락) |
| :--- | :--- | :--- |
| 줄 서는 곳 | DB 행 (`SELECT ... FOR UPDATE`) | Redis 키 (`SET lock:listing:{id} 토큰 NX PX 5000`) |
| 기다리는 동안 DB 커넥션 | **잡고 기다림** → 몰리면 커넥션 풀 고갈 위험 | 안 잡음 (락을 얻은 뒤에 트랜잭션 시작) |
| 서버 여러 대 | 안전 (모두 같은 DB를 봄) | 안전 (모두 같은 Redis를 봄) |
| 실패 모드 | 락 대기 타임아웃 | 작업이 leaseTime보다 길면 락이 먼저 만료 · Redis 장애 |
| 구현 난이도 | 쉬움 (`@Lock(PESSIMISTIC_WRITE)`) | 어려움 (토큰 · Lua · 만료 · 재시도) |
| 이 구현의 대기 방식 | DB가 깨워 줌 | 스핀: 실패하면 잠깐 자고 재시도 (지수 백오프 + 지터) |

> 서버를 늘렸을 때 깨지는 건 `synchronized` / `ReentrantLock` 같은 **JVM 안의 락**이다. (C#의 `lock` 과 같다.)
> DB 락과 Redis 락은 둘 다 "모든 서버가 함께 보는 곳"에 있어서 서버 대수와 상관없이 안전하다.

### 빠른 실패 (fast-fail)

매물은 한 번 SOLD/CANCELED 가 되면 다시 ON_SALE 로 돌아가지 않는다.
그래서 락 없이 읽은 상태가 SOLD면 그대로 믿고 바로 거절해도 안전하다. (반대로 ON_SALE 이라고 읽었으면 락 안에서 반드시 다시 확인)
효과: 이미 팔린 뒤에 들어온 요청은 락 줄에 서지 않는다.

### 테스트에서 본 시간 (⚠️ 성능 측정 아님)

`ConcurrentPurchaseTest` 의 "100명 동시 구매" 로그 (H2 + jedis-mock, 개발 PC):

| 실행 | PESSIMISTIC | REDIS |
| :--- | ---: | ---: |
| 1차 | 42ms | 1,839ms |
| 2차 | 55ms | 102ms |

같은 코드인데 REDIS는 18배 흔들렸다. 스핀 대기는 "언제 다시 시도하느냐"(백오프·지터)와 JIT 워밍업에 따라 결과가 크게 달라진다.
→ 한 번 돌린 JUnit 시간은 성능 근거가 될 수 없다. 비교는 k6로 여러 번 재서 한다. ([loadtest.md](loadtest.md))
→ 개선 아이디어: Redisson처럼 락 해제를 pub/sub로 알려 주기, 기다리는 중에 매물이 SOLD가 되면 줄에서 빠지기.

## 4. 원장 (`trade_logs`)

**한 줄 = 한 유저의 자산이 얼마나 변했나** (부호 있는 변화량). INSERT만 하고 UPDATE·DELETE는 하지 않는다. (`@Immutable`)

| 타입 | 언제 | `amount_delta` | `quantity_delta` |
| :--- | :--- | ---: | ---: |
| CHARGE | 테스트 충전 | +충전액 | 0 |
| GRANT | 아이템 지급 (가입 선물 · 운영자) | 0 | +수량 |
| LIST | 판매 등록 (인벤토리 → 거래소에 맡김) | 0 | −수량 |
| CANCEL | 등록 취소 (거래소 → 인벤토리) | 0 | +수량 |
| PURCHASE | 구매 (구매자의 줄) | −총액 | +수량 |
| SALE | 판매 완료 (판매자의 줄) | +총액 | 0 (등록할 때 이미 빠짐) |

**대사(對査) 4가지** — `LedgerAuditService`, 운영자 API `GET /api/admin/ledger/audit`, 모든 통합 테스트 끝

1. 유저마다 `SUM(amount_delta)` = `users.wallet_balance`
2. (유저, 아이템)마다 `SUM(quantity_delta)` = `user_items.quantity`
3. SOLD 매물마다 원장이 정확히 2줄 (PURCHASE + SALE)
4. 아이템마다 GRANT 총량 = 인벤토리 총합 + 판매 중 매물에 맡겨진 수량 → 아이템이 복제되거나 사라지지 않았다

검사 쿼리 여러 개를 `REPEATABLE_READ` 트랜잭션 하나로 묶어, 검사 도중 들어온 거래 때문에 틀리게 보이지 않게 한다.

## 5. 랭킹 (Redis ZSET)

| 항목 | 내용 |
| :--- | :--- |
| 키 | `ranking:weekly:{ISO 주차}` 예) `ranking:weekly:2026-W50`, TTL 30일 |
| 점수 | 이번 주 거래액 (구매 + 판매) |
| 쓰기 | 구매 커밋 **뒤** `ZINCRBY` ×2 (구매자, 판매자) — `@TransactionalEventListener(AFTER_COMMIT)` |
| 읽기 | TOP N: `ZREVRANGE 0 N-1 WITHSCORES` / 내 순위: `ZREVRANK` + `ZSCORE` |
| 재구축 | 원장 `GROUP BY` → 임시 키에 1,000명씩 `ZADD` → `RENAME` 으로 한 번에 교체 (재구축 중에도 조회는 옛 랭킹) |
| 주기 | 10분마다. 서버가 여러 대여도 분산 락(대기 없이 한 번만 시도)으로 **한 대만** 실행 |

- **왜 커밋 뒤에?** 트랜잭션 안에서 Redis에 올리면, 나중에 롤백돼도 점수는 남는다(유령 점수). Redis는 DB 트랜잭션에 같이 묶이지 않기 때문. → `RankingIntegrationTest` 가 증명.
- **반영에 실패하면?** 구매는 이미 성공이다. 경고 로그만 남기고, 다음 재구축이 원장 기준으로 메운다.
- **DB 직접 집계는 왜 느려지나?** 커버링 인덱스 `(type, created_at, user_id, amount_delta)` 덕에 테이블은 안 읽지만, 그 주의 거래 **전부**를 모아 합치고 정렬해야 한다. 거래가 쌓일수록 느려진다. ZSET은 정렬된 채로 유지되므로 TOP 100은 `O(log N + 100)`.

## 6. 인증

- **Access Token 30분**: 서명만 검사 (DB 조회 없음).
- **Refresh Token 14일**: Redis에 **해시**로 저장 → 서버가 무효화할 수 있다.
- **회전(rotation)**: 재발급할 때마다 Refresh Token도 새로 준다. 이미 쓴 옛 토큰이 다시 오면 탈취로 보고 저장된 토큰을 지워 강제 재로그인. 비교와 교체는 Lua 스크립트로 한 번에.
- 로그인 실패는 이메일이 없든 비밀번호가 틀리든 같은 응답 → 가입된 이메일 목록이 새지 않는다.
- `JWT_SECRET` 이 없으면 서버가 시작하지 않는다. (dev·test 프로필만 임시 키 허용)

## 7. 시간

시각은 전부 `Clock` 빈 하나에서 가져온다. (Asia/Seoul, 마이크로초 단위로 끊김)
- 테스트에서 시간을 고정하고 싶으면 이 빈만 바꾸면 된다.
- DB 컬럼 `DATETIME(6)` 과 정밀도가 같아서, 첫 응답의 시각과 DB에 저장된 시각이 똑같다. ([troubleshooting.md](troubleshooting.md) 6번)
