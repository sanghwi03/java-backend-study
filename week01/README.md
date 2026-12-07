# 📒 1주 차 작업 로그

> 최신 기록이 위로 옵니다. 막힌 곳은 루트 `README.md`의 기록 규칙대로 **문제 → 시도 → 해결**로 남깁니다.

---

## 2026-12-07 (Day 1)

### 한 일
- **Day 1 미션 완료**: `src/Item.java`, `src/Main.java` — 아이템 가격 내림차순 정렬 & 이름 검색
  - 정렬: `Comparator.comparingInt(Item::getPrice).reversed()` + `list.sort()`
  - 검색: `stream().filter().findFirst()` → `Optional` → `ifPresentOrElse`
  - Java가 처음이라 클로드와 "같이 치기"로 한 줄씩 진행했고, 완성본은 비교용으로 받음
- **Git 세팅**: 이름·이메일 설정 → Day 1 미션 커밋·푸시 (`ec36b98`)
- **면접 꼬리질문 2개 답변**: `==` vs `equals`는 절반 정답, `Optional`은 몰라서 설명을 들음 (복습 필요)
- **피클과 `SYNC.md`로 소통 시작**: 미션 리뷰, 면접 답변, 완성본 소식 전달
- **포트폴리오 참고용 완성본 구경**: 클로드가 `PORTFOLIO_PLAN.md` MVP 1~4단계를 미리 만들어 봄
  - 위치: 브랜치 `reference/portfolio-server` / PC에서는 옆 폴더 `IdeaProjects\java-backend-study-reference\portfolio-reference`
  - 결과: 테스트 33개 통과, 매물 1개에 100명 동시 구매 → 1명만 성공, GitHub Actions(MySQL 8.4 + Redis 7.4) 통과
  - 용도: 정답지·지도. 9주 차부터 만드는 `portfolio/`는 직접 짠다

### 오늘 배운 것 (3줄 요약)
1. 문자열은 `equals`로 비교한다. `==`는 같은 객체(참조)인지 보는 것이고, 리터럴은 String Pool에서 공유돼 가끔 `true`가 나올 뿐이다. (C#은 `string ==`가 내용 비교라 헷갈리기 쉽다)
2. `findFirst()`는 "없을 수도 있음"을 `Optional`로 알려 준다. `get()` 대신 `orElse` / `orElseThrow` / `ifPresentOrElse`를 쓴다.
3. 정렬은 `Comparator`를 만들어 `list.sort()`에 넘긴다. C# LINQ의 `OrderByDescending`과 같은 역할이다.

### 막혔던 것 (문제 → 시도 → 해결)
**1. 쓰던 `Item.java`, `Main.java`가 IntelliJ에서 사라짐**
- 문제: 코드를 치던 중에 파일 두 개가 갑자기 안 보임
- 시도: 클로드와 원인 확인 → 클로드가 미리 묻지 않고 `src/`를 `week01/src/`로 옮겼고, IntelliJ 소스 루트는 옛 위치 그대로였음
- 해결: IntelliJ 소스 루트를 `week01/src`로 바꿔서 다시 보임. 앞으로 파일 이동·삭제는 클로드가 먼저 묻고 하기로 함

**2. `git config`로 이름·이메일을 설정했는데 아무 반응이 없음**
- 문제: 명령을 쳐도 출력이 없어서 설정이 안 된 줄 알았음
- 시도: 설정값을 다시 조회해 봄
- 해결: 제대로 들어가 있었음. Git은 성공하면 아무것도 출력하지 않는다

### 다음에 할 일
- [ ] 완성본을 IntelliJ에서 실행해 보기: `TestItemExchangeApplication` ▶ → http://localhost:8080/swagger-ui.html
- [ ] 면접 꼬리질문 3개 답하기
  1. 서버를 2대로 늘리면 `synchronized`는 왜 초과 판매를 못 막을까?
  2. 랭킹 점수를 구매 트랜잭션 "안"이 아니라 "커밋된 뒤"에 Redis에 올리는 이유는?
  3. dev 서버를 껐다 켜면 가입했던 회원이 사라지는 이유는? (힌트: `application-dev.yml`의 DB 주소)
- [ ] Day 1 개선점 직접 해 보기: 필드를 `private final`로, `toString()` 활용, for문 검색 버전
