# 🛒 게임 아이템 거래소 & 실시간 랭킹 서버 — 참고용 완성본

> ⚠️ **이 폴더는 클로드(AI)가 만든 "참고용 완성본"입니다.**
> 9~16주 차에 직접 만들 `portfolio/` 와는 **별개**입니다. 완성하면 어떤 모습인지 미리 보고, 막혔을 때 비교해 보는 지도로 씁니다.
> 그대로 복사해서 내 포트폴리오로 내면 면접 꼬리질문 두세 번에 바로 드러납니다. **이해한 만큼만 내 손으로 다시 짜기.**

| 항목 | 내용 |
| :--- | :--- |
| 기능 | 회원·JWT · 지갑 · 인벤토리 · 거래소(등록·검색·취소) · 구매(동시성·멱등성) · 원장 대사 · 주간 거래왕 랭킹 |
| 기술 | Java 21 · Spring Boot 3.5 · Spring Data JPA(Hibernate) · Flyway · MySQL 8 · Redis(ZSET·분산 락) · Spring Security + JWT · Swagger(springdoc) |
| 테스트 | **33개 전부 통과** — H2 + 내장 Redis(로컬), 진짜 MySQL 8.4 + Redis 7.4(GitHub Actions). 매물 1개에 100명 동시 구매 → 성공 1명, 락 전략 2가지 모두 |
| 실행 | MySQL·Redis 설치 없이 IntelliJ ▶ 한 번 (H2 + 내장 Redis + 데모 데이터) |

---

## 1. 실행해 보기

### 방법 A — IntelliJ (추천)

1. IntelliJ → **File → Open** → `java-backend-study/portfolio-reference` 폴더 선택 → Trust Project → Gradle 로딩 기다리기 (처음엔 몇 분)
2. `src/test/java/io/github/sanghwi03/itemexchange/TestItemExchangeApplication.java` 열기 → `main` 옆 ▶ 클릭
3. 콘솔에 `[dev] 데모 데이터 준비 완료` 가 보이면 → 브라우저에서 **http://localhost:8080/swagger-ui.html**

> 왜 `test` 폴더에 있나? 설치 없이 띄우려고 쓰는 H2(메모리 DB)·jedis-mock(자바로 만든 Redis)이 "테스트용 라이브러리"라서요. 운영용 jar에는 들어가지 않습니다.

### 방법 B — 터미널

```powershell
cd portfolio-reference
./gradlew bootTestRun     # 서버 실행 (Ctrl+C로 종료)
./gradlew test            # 테스트 33개 실행 → build/reports/tests/test/index.html
```

### 방법 C — Docker (운영과 같은 MySQL 8.4 + Redis 7.4)

Docker Desktop이 필요합니다. `.env.example` 을 복사해 `.env` 를 만들고 값을 채운 뒤 `docker compose up -d --build`.

### Swagger에서 눌러 보는 순서

1. `POST /api/auth/signup` 으로 가입 → 시작 아이템(포션 10 · 가죽 방패 2 · 롱소드 1)이 들어옴
2. `POST /api/auth/login` → 응답의 `accessToken` 복사 → 오른쪽 위 **Authorize** 에 붙여넣기
3. `POST /api/wallet/charge` 에 `{"amount": 20000}`
4. `GET /api/listings` 로 매물 확인 → `POST /api/listings/{listingId}/purchase` (헤더 `Idempotency-Key` 에 아무 문자열)
5. **같은 키로 한 번 더** 보내 보기 → `"replayed": true`, 잔액은 그대로 (두 번 결제되지 않음)
6. `GET /api/rankings/top`, `GET /api/rankings/me` 로 랭킹 확인

---

## 2. 코드 구조

```
portfolio-reference/
├─ build.gradle · settings.gradle · gradlew       Gradle 빌드 (Java 21, Spring Boot 3.5)
├─ Dockerfile · docker-compose.yml · .env.example  컨테이너 실행 (비밀값은 .env, git에 안 올라감)
├─ k6/                                             부하 테스트 시나리오 3종 (ramp · spike · ranking)
├─ docs/                                           설계 · 부하 테스트 · 배포 · 트러블슈팅
└─ src/
   ├─ main/java/io/github/sanghwi03/itemexchange/
   │  ├─ ItemExchangeApplication.java   시작점 (main)
   │  ├─ global/                        여러 기능이 같이 쓰는 것
   │  │  ├─ config/                     보안 규칙 · 시계(Clock) · Swagger
   │  │  ├─ security/                   JWT 발급·검증 · 인증 필터
   │  │  ├─ lock/                       Redis 분산 락 · 락 전략 템플릿
   │  │  ├─ error/                      에러 코드 · 공통 에러 응답
   │  │  └─ common/                     생성/수정 시각 · 페이지 응답
   │  ├─ user/                          회원 엔티티 · 잔액 조건부 UPDATE
   │  ├─ auth/                          회원가입 · 로그인 · 토큰 재발급(Refresh Token 회전)
   │  ├─ wallet/                        잔액 · 테스트 충전 · 내 원장
   │  ├─ item/                          아이템 마스터 데이터
   │  ├─ inventory/                     인벤토리(보유 수량)
   │  ├─ market/                        거래소 등록 · 검색 · 취소
   │  ├─ trade/                         ★ 구매 트랜잭션 · 원장 · 원장 대사
   │  ├─ ranking/                       ★ Redis ZSET 주간 랭킹
   │  └─ admin/                         운영자 API
   ├─ main/resources/
   │  ├─ application.yml                운영 설정 (비밀값은 전부 환경 변수)
   │  └─ db/migration/                  Flyway: V1 테이블 5개 · V2 아이템 시드
   └─ test/
      ├─ java/.../TestItemExchangeApplication.java   ▶ 설치 없이 서버 실행
      ├─ java/.../dev/DevDataInitializer.java        데모 데이터 (봇 5명 · 매물 · 거래)
      ├─ java/.../support/                           테스트 공통 도구 (내장 Redis · 데이터 생성기)
      ├─ java/.../trade/ConcurrentPurchaseTest.java  ★ 100명 동시 구매
      └─ resources/application-{test,ci,dev}.yml
```

기능 폴더 안은 모두 같은 3층 구조입니다. (C# ASP.NET으로 치면)

| 폴더 | 하는 일 | C#에서 비슷한 것 |
| :--- | :--- | :--- |
| `api/` | HTTP 요청·응답 (Controller, 요청/응답 DTO) | Controller + ViewModel |
| `application/` | 업무 흐름, 트랜잭션 경계 (Service, Facade) | Service 계층 |
| `domain/` | 엔티티 + Repository(DB 접근) | EF Core 엔티티 + DbContext |

---

## 3. 코드 읽는 순서 (입문자용)

한 번에 다 읽으려 하지 말고, 위에서부터 하나씩. 파일마다 맨 위 주석에 "왜 이렇게 했는지"를 적어 뒀습니다.

1. `ItemExchangeApplication.java` — 시작점. `@SpringBootApplication` 하나가 하는 일
2. `user/domain/User.java` — 엔티티. 생성자를 막고 `create()` 로만 만드는 이유
3. `user/domain/UserRepository.java` — 인터페이스뿐인데 동작한다? (Spring Data가 구현체를 만들어 줌) + **조건부 UPDATE**
4. `auth/application/AuthService.java` — `@Transactional`: 가입 + 시작 아이템 지급이 한 묶음
5. `global/security/JwtAuthenticationFilter.java` — 요청마다 토큰 검사 (ASP.NET 미들웨어와 비슷)
6. `market/application/MarketService.java` — 판매 등록 = 인벤토리에서 빼서 거래소에 맡기기(에스크로)
7. ★ `trade/application/PurchaseFacade.java` → `PurchaseService.java` — 구매 한 건의 전체 흐름
8. ★ `global/lock/ListingLockTemplate.java` · `RedisDistributedLock.java` — 락 두 가지
9. `trade/application/LedgerAuditService.java` — "원장 합계 = 잔액"을 SQL로 검사
10. `ranking/application/RankingService.java` · `RankingEventListener.java` — Redis ZSET, 커밋 뒤에만 반영
11. 테스트: `trade/ConcurrentPurchaseTest.java` → `ranking/RankingIntegrationTest.java` → `market/MarketApiTest.java`

---

## 4. API 목록

🔓 로그인 불필요 · 🔑 로그인 필요 · 👑 운영자(ADMIN)

| 메서드 | 경로 | | 설명 |
| :--- | :--- | :---: | :--- |
| POST | `/api/auth/signup` | 🔓 | 회원가입 (시작 아이템 지급) |
| POST | `/api/auth/login` | 🔓 | 로그인 → Access(30분) / Refresh(14일) 토큰 |
| POST | `/api/auth/reissue` | 🔓 | 토큰 재발급 (Refresh Token 회전, 재사용 감지) |
| POST | `/api/auth/logout` | 🔑 | 로그아웃 (Refresh Token 삭제) |
| GET | `/api/wallet` | 🔑 | 잔액 |
| POST | `/api/wallet/charge` | 🔑 | 테스트 충전 (1회 최대 1,000,000) |
| GET | `/api/wallet/logs` | 🔑 | 내 원장 (최신순) |
| GET | `/api/items` | 🔓 | 아이템 목록 |
| GET | `/api/inventory` | 🔑 | 내 인벤토리 |
| GET | `/api/listings` | 🔓 | 거래소 검색 (`keyword` 앞부분 일치, `itemId`, `status`, `sort`, `page`, `size`) |
| GET | `/api/listings/{listingId}` | 🔓 | 매물 상세 |
| GET | `/api/listings/me` | 🔑 | 내가 등록한 매물 |
| POST | `/api/listings` | 🔑 | 판매 등록 |
| POST | `/api/listings/{listingId}/cancel` | 🔑 | 등록 취소 (맡긴 아이템 돌려받기) |
| POST | `/api/listings/{listingId}/purchase` | 🔑 | **구매** (`Idempotency-Key` 헤더 필수) |
| GET | `/api/rankings/top` | 🔓 | 주간 거래왕 TOP N (Redis) |
| GET | `/api/rankings/top/db` | 🔓 | 같은 결과를 DB에서 직접 집계 (성능 비교용) |
| GET | `/api/rankings/me` | 🔑 | 내 순위 |
| POST | `/api/admin/items` | 👑 | 아이템 추가 |
| POST | `/api/admin/rankings/rebuild` | 👑 | 랭킹 재구축 (원장 기준) |
| GET | `/api/admin/ledger/audit` | 👑 | 원장 대사 결과 |

에러는 전부 `{"code": "MARKET_002", "message": "...", "errors": [...]}` 형식. 코드 목록은 `global/error/ErrorCode.java`.

---

## 5. 설계 포인트 3가지 (자세히: [docs/design.md](docs/design.md))

1. **동시성** — 매물 락을 두 방식(DB 비관적 락 / Redis 분산 락)으로 구현하고 같은 테스트로 비교. 돈·수량은 조건부 UPDATE, 유저 행은 항상 id 순서로 잠가 데드락 방지, `@Version` 은 최후 방어선, `Idempotency-Key` 로 중복 결제 차단.
2. **원장** — 자산이 움직일 때마다 `trade_logs` 에 "누가 얼마나 늘고 줄었나"(부호 있는 변화량)를 INSERT만. `SUM` 하면 바로 잔액·보유 수량이 나오므로 SQL 한 번으로 대사(對査)할 수 있다.
3. **랭킹** — 점수 = 이번 주 거래액. 거래가 **커밋된 뒤에만** Redis ZSET에 `ZINCRBY`. Redis가 날아가도 원장으로 다시 만들어 `RENAME` 으로 한 번에 교체.

---

## 6. 테스트 결과

`./gradlew test` → **33개 통과** (H2 MySQL 호환 모드 + jedis-mock)

| 테스트 | 무엇을 증명하나 |
| :--- | :--- |
| `ConcurrentPurchaseTest` (8) | 100명 동시 구매 → 성공 1 · 같은 멱등키 10번 → 결제 1번 · 잔액 10,000으로 3,200짜리 10개 → 3개만 · 취소 vs 구매 경쟁 → 하나만. **PESSIMISTIC / REDIS 각각** |
| `RankingIntegrationTest` (3) | 커밋된 거래만 점수 반영 · 롤백은 흔적 없음 · Redis = DB 집계, 키를 지워도 재구축으로 복구 |
| `MarketApiTest` (3) | HTTP로 등록 → 검색 → 구매 → 멱등 재요청 → 원장 대사 / 실패 코드들 / 취소 |
| `AuthApiTest` (7) | 가입·로그인·충전 · 중복 이메일 · 입력 검증 · 401/403 · 공개 API · Refresh Token 회전 |
| `RedisDistributedLockTest` (4) | 상호 배제 · 대기 시간 초과 · 자동 만료 · 남의 락은 안 지움 |
| `JwtProviderTest` (5) · `RankingSeasonTest` (3) | 토큰 위조·만료 · ISO 주차 경계 |

- 모든 통합 테스트 끝에 `assertLedgerIsConsistent()` → 원장 대사가 깨지면 실패.
- **진짜 MySQL 8.4 + Redis 7.4** 로도 같은 33개를 돌린다: GitHub Actions의 `테스트 (MySQL 8.4 + Redis 7.4)` 잡 (`TEST_PROFILE=ci`). 첫 실행에서 H2 · MySQL · Docker 빌드 3개 잡 모두 통과. (이 PC에는 Docker가 없어 로컬에서는 H2로만 돌림)

---

## 7. 기획서(PORTFOLIO_PLAN.md)와 달라진 점

| 기획서 | 이 구현 | 이유 |
| :--- | :--- | :--- |
| `trade_logs`: `from_user_id` / `to_user_id` / `amount` | `user_id` + `counterparty_id` + **부호 있는** `amount_delta` · `quantity_delta` (구매 1건 = 구매자 줄 + 판매자 줄) | `SUM(amount_delta) GROUP BY user_id` 가 곧 잔액 → 대사 SQL이 단순해짐 |
| 원장 타입 CHARGE / PURCHASE / SALE / CANCEL | **GRANT**(아이템 지급) · **LIST**(판매 등록) 추가 | 아이템이 움직이는 모든 순간을 남겨야 "인벤토리 = 원장 합계"가 성립 |
| `idempotency_key` 전역 UNIQUE | `UNIQUE(user_id, idempotency_key)` | 키는 클라이언트가 만든다 → 유저별로 구분해야 남의 키와 부딪히지 않음 |
| — | `users.role`, 각 테이블 `created_at`/`updated_at`, `market_listings.version` 추가 | 운영자 API, 감사 추적, 낙관적 락(최후 방어선) |
| `items(name)` 일반 인덱스 | `UNIQUE(name)` | 마스터 데이터 이름은 중복되면 안 됨 (UNIQUE도 인덱스 역할) |
| 거래소 인덱스 2개 | `(status, created_at)` 추가 = 3개 | 기본 정렬이 최신순 |
| API 경로 `/auth/login`, `/ranking/top` | `/api/auth/login`, `/api/rankings/top` | `/api` 접두사로 문서·보안 규칙을 한곳에서 관리 |
| 랭킹 점수 "거래 금액·승리 등" | 이번 주 거래액(구매 + 판매), ISO 주차 시즌 `ranking:weekly:2026-W50` | 게임 플레이가 없는 서버라 거래액만 |
| 랭킹 1분마다 동기화 | 커밋 직후 실시간 반영 + 10분마다 원장 기준 재구축(분산 락으로 한 대만) | 평소엔 실시간, 누락은 재구축이 메움 |
| Redis 락: Redisson 또는 SET NX PX + Lua | **SET NX PX + Lua** 직접 구현 | 원리를 보여 주려고. 대신 대기 방식이 스핀(재시도)이라 대기열이 길면 느림 → Redisson의 pub/sub 대기가 개선책 |
| AWS 배포 · CI/CD | **CI만** (GitHub Actions: H2 테스트 · MySQL 테스트 · Docker 빌드). 배포는 [docs/deploy.md](docs/deploy.md)에 계획만 | 계정·비용이 드는 일이라 직접 해야 함 |
| 보상 트랜잭션(역분개) | 없음 | 외부 결제 연동이 없어 되돌릴 대상이 없음 |
| — | 가입 시 시작 아이템, Refresh Token 회전 + 재사용 감지, 운영자 API(원장 대사 등) 추가 | 새 유저도 바로 팔 게 있게 / 토큰 탈취 대응 / 시연용 |

### ⚠️ 기획서 문장 하나 바로잡기

> 기획서: "서버를 2대로 늘리자 **A(DB 비관적 락)는 초과 판매가 발생**해 B로 전환했습니다."

이건 **틀린 예상**입니다. 비관적 락(`SELECT ... FOR UPDATE`)은 **DB가** 거는 락이라, 서버가 2대여도 같은 DB를 보는 한 안전합니다.
서버를 늘렸을 때 깨지는 건 **JVM 안에서만 통하는 락**(`synchronized`, `ReentrantLock` — C#의 `lock` 과 같음)입니다.
면접에서는 이렇게 말하는 게 맞습니다: "JVM 락은 서버가 2대면 깨진다 → DB 락이나 Redis 락이 필요하다. 둘 다 안전하지만, DB 락은 대기하는 동안 DB 커넥션을 잡고 있어 DB에 부담이 가고, Redis 락은 DB 밖에서 줄을 세운다."

---

## 8. 아직 안 한 것 (= 직접 해 볼 부분)

- [ ] k6 부하 테스트 측정 → [docs/loadtest.md](docs/loadtest.md) 표 채우기 (숫자는 지어내지 않기)
- [ ] AWS 배포 → [docs/deploy.md](docs/deploy.md)
- [ ] Unity 클라이언트 4화면 + 15초 동시 구매 시연 GIF
- [ ] MySQL에서 `EXPLAIN` 으로 검색 쿼리가 인덱스를 타는지 확인

## 9. 문서

- [docs/design.md](docs/design.md) — 구매 흐름 그림, 락 전략 비교, 원장·랭킹 설계
- [docs/loadtest.md](docs/loadtest.md) — k6 실행법과 결과 표 (빈칸)
- [docs/deploy.md](docs/deploy.md) — AWS 배포 계획
- [docs/troubleshooting.md](docs/troubleshooting.md) — 만들면서 실제로 막힌 것들
