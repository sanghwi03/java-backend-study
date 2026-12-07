# 트러블슈팅 로그

> 이 완성본을 만들면서 **실제로 겪은 것만** 적었습니다. (증상 → 원인 → 해결 → 배운 점)
> 직접 만들 때는 내가 겪은 것으로 이 문서를 새로 쓰면 됩니다. 면접에서 가장 많이 물어보는 곳입니다.

---

### 1. Repository에 만든 메서드가 JPA 기본 메서드를 덮어씀

- **증상**: 컴파일할 때 deprecation 경고. `ItemRepository` 에 직접 만든 `getById(Long)` 가 원인.
- **원인**: `JpaRepository` 에 이미 `getById(ID)` 가 있다 (deprecated, DB를 조회하지 않고 지연 프록시를 돌려줌). 내 메서드가 그걸 덮어써서, 이름만 보고는 어느 쪽인지 헷갈린다.
- **해결**: `getByIdOrThrow` 로 이름을 바꿨다. (없으면 `ITEM_NOT_FOUND`)
- **배운 점**: Spring Data 인터페이스를 상속하면 물려받는 메서드 이름부터 확인하기. `getReferenceById` 는 실제 조회 없이 프록시를 준다.

### 2. 테스트 도우미 빈이 주입되지 않을 뻔함 (작성 중 발견)

- **증상**: `@TestComponent` 를 붙인 `TestDataFactory` 를 테스트에서 `@Autowired` 하려 함.
- **원인**: Spring Boot는 `@TestComponent` 를 컴포넌트 스캔에서 **일부러 뺀다.** (테스트 전용 빈이 다른 테스트에 섞이지 않게)
- **해결**: 통합 테스트 부모 클래스에 `@Import(TestDataFactory.class)`.

### 3. 같은 멱등키로 다시 보낸 요청이 "이미 팔림"으로 거절될 수 있는 틈 (코드 리뷰 중 발견)

- **상황**: 같은 `Idempotency-Key` 요청 두 개가 거의 동시에 온다.
  ① A가 멱등키 확인 → 기록 없음 ② B가 구매를 끝내고 커밋 ③ A가 매물 상태 확인 → SOLD → 409
- **문제**: 같은 키는 "처음 결과를 그대로" 돌려줘야 하는데 실패를 받는다 → 클라이언트는 결제가 됐는지 모른다.
- **해결**: 빠른 실패로 거절하기 직전에 멱등키를 한 번 더 확인한다. (`PurchaseFacade`)
- **검증**: `ConcurrentPurchaseTest` "같은 Idempotency-Key로 10번 동시에" → 10개 모두 성공 응답, 결제는 1번.

### 4. 테스트는 통과하는데 로그에 Unique index violation(23505)이 찍힘

- **증상**: `SQL Error: 23505 ... uk_user_items_user_item` (첫 실행 때 9번)
- **원인**: 같은 유저가 동시에 여러 개를 사면, 요청마다 인벤토리 칸(user, item)이 없을 때 새로 만든다 → 동시에 INSERT → 한 요청만 성공.
- **처리**: 예상된 상황이다. `DataIntegrityViolationException` 을 잡고 넘어간다. (이미 누가 만들었다는 뜻)
- **칸을 트랜잭션 밖에서 미리 만드는 이유**: 트랜잭션 안에서 "UPDATE 했더니 0줄 → INSERT" 를 하면, MySQL(REPEATABLE READ)은 빈 구간에 갭 락을 걸어 다른 INSERT와 데드락이 날 수 있다. 미리 만들어 두면 트랜잭션 안에서는 이미 있는 행을 UPDATE만 한다. (MySQL에서 직접 재현해 보지는 않았음 — 설계상의 이유)
- **남은 과제**: 정상 상황인데 ERROR 로그가 찍혀 운영 알람을 헷갈리게 할 수 있다 → `INSERT IGNORE` / `ON DUPLICATE KEY UPDATE` 로 바꾸는 방법 검토.

### 5. 테스트 클래스패스에 `org.json` 클래스가 두 벌

- **증상**: 테스트 시작 때 `Found multiple occurrences of org.json.JSONObject on the class path` 경고.
- **원인**: jedis-mock → jedis → `org.json:json`, 그리고 spring-boot-starter-test → JSONassert → `android-json`. 패키지·클래스 이름이 같다.
- **해결**: `spring-boot-starter-test` 에서 `android-json` 을 제외 (Spring Boot 문서가 권하는 방법). 다시 돌려 경고가 사라진 것을 확인.

### 6. 멱등 재요청 응답의 시각이 첫 응답과 미세하게 다름

- **증상** (서버를 띄우고 curl로 확인): 첫 구매 응답 `purchasedAt: ...13.2109274` (소수 7자리), 같은 키 재요청 `...13.210927` (6자리).
- **원인**: Windows의 `LocalDateTime.now()` 는 0.1µs(7자리)까지 나오는데, DB 컬럼 `DATETIME(6)` 은 1µs(6자리)까지만 저장한다. 재요청은 DB 값을 읽어 돌려주므로 잘린 값이 나간다.
- **해결**: 시계 자체를 µs 단위로 끊었다. `Clock.tick(Clock.system(SEOUL), Duration.ofNanos(1_000))`
- **검증**: `MarketApiTest` 에 "재요청의 `purchasedAt` == 첫 응답" 단언을 추가해 통과.

### 7. 같은 동시성 테스트인데 걸린 시간이 18배 차이

- **관찰**: 100명 동시 구매, REDIS 전략: 1차 1,839ms → 2차 102ms. (PESSIMISTIC은 42ms / 55ms)
- **원인 추정**: Redis 락은 스핀 대기(실패하면 잠깐 자고 다시 시도)라서, 자는 시간(백오프 + 지터)과 JIT 워밍업에 따라 결과가 크게 흔들린다.
- **배운 점**: 테스트 한 번의 시간으로 성능을 말하면 안 된다 → k6로 여러 번 재서 중간값을 쓴다.

---

### 8. GitHub Actions 경고: Node.js 20 지원 종료 · setup-java v4 지원 종료

- **증상**: 첫 CI는 통과했지만 경고 5개. "Node.js 20 is deprecated ... actions/checkout@v4, actions/setup-java@v4 ...", "setup-java v4 is deprecated".
- **해결**: 각 액션의 릴리스 노트를 확인하고 최신 메이저로 올림 — `checkout@v7`, `setup-java@v6`, `upload-artifact@v7`, `wrapper-validation@v5`.
- **함정**: `gradle/actions` 는 v6부터 캐시 기능이 별도 상용 약관(비공개 컴포넌트)으로 바뀌어 "올리면 약관에 동의한 것"이 된다. 그래서 `setup-gradle` 대신 `setup-java` 의 내장 Gradle 캐시(`cache: gradle`)를 쓰고, wrapper 검증만 MIT 라이선스인 v5로 둠.
- **배운 점**: 버전을 올리기 전에 릴리스 노트(특히 Breaking Changes · 라이선스)를 먼저 읽는다.

---

### 아직 확인하지 못한 것

- **MySQL에서의 테스트는 로컬에서 재현해 보지 않음**: 이 PC에 Docker가 없다. GitHub Actions의 `테스트 (MySQL 8.4 + Redis 7.4)` 잡에서는 통과.
- **k6 부하 테스트**: 미측정 ([loadtest.md](loadtest.md))
