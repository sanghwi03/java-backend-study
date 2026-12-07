# 부하 테스트 (k6)

> ⚠️ **아직 측정하지 않았습니다.** 아래 결과 표는 빈칸입니다.
> 이 완성본을 만든 PC에는 k6가 없어서 돌려 보지 못했고, 숫자를 지어내지 않으려고 비워 둡니다.
> 표의 "목표" 열은 스크립트의 `thresholds` 값(통과 기준)이지 측정값이 아닙니다.

## 준비

1. k6 설치 (Windows): `winget install k6 --source winget`
2. 서버 띄우기 — 측정은 **MySQL + Redis** 로 (`docker compose up -d --build`).
   H2 + 내장 Redis(`bootTestRun`)는 스크립트가 돌아가는지 확인하는 용도로만.
3. 서버와 k6를 같은 PC에서 돌리면 서로 CPU를 나눠 쓴다 → 결과에 측정 환경을 꼭 적는다.

## 시나리오 3종 (기획서와 같은 구성)

| 파일 | 내용 | 바꿀 수 있는 값 | 목표 (`thresholds`) |
| :--- | :--- | :--- | :--- |
| `k6/ramp.js` | 0→100 VU 1분, 100 VU 3분 유지. 목록 검색 60% · 랭킹 25% · 구매 15% | `MAX_VUS`, `SELLERS`, `BUYERS` | 에러율 < 1%, 목록 p95 < 300ms, 랭킹 p95 < 200ms, 구매 p95 < 500ms |
| `k6/spike.js` | 매물 1개에 `BUYERS`명이 동시에 구매 | `BUYERS` (기본 100) | 성공 **정확히 1건**, 끝나고 매물 SOLD |
| `k6/ranking.js` | 랭킹 TOP 100을 초당 `RATE`번: Redis 1분 → DB 집계 1분 | `RATE` (기본 500) | 비교용: `ranking_redis_ms` vs `ranking_db_ms` |

```powershell
k6 run k6/spike.js
k6 run -e BASE_URL=http://localhost:8080 k6/ramp.js
k6 run k6/ranking.js
```

- **락 전략 비교**: `.env` 의 `LISTING_LOCK_STRATEGY` 를 `PESSIMISTIC` / `REDIS` 로 바꿔 서버를 다시 띄우고 `spike.js` 를 각각 실행.
- **랭킹 비교**는 원장이 충분히 쌓인 뒤에 의미가 있다. (`ramp.js` 를 몇 번 돌린 뒤 실행, 측정 당시 `trade_logs` 행 수도 적기)
- 테스트 유저의 비밀번호는 실행할 때마다 무작위로 만든다. (스크립트에 고정 비밀번호 없음)

## 결과 (측정 후 채우기)

**측정 환경**: CPU · RAM · OS · MySQL/Redis 실행 방식 · k6와 같은 PC인지 · 날짜

### 랭킹 TOP 100 — DB 직접 집계(Before) vs Redis ZSET(After)

| 지표 | Before (DB) | After (Redis) | 개선 |
| :--- | :--- | :--- | :--- |
| p95 응답 | | | |
| 처리량 (req/s) | | | |
| dropped_iterations (목표 속도를 못 따라간 횟수) | | | |
| 에러율 | | | |
| 측정 당시 `trade_logs` 행 수 | | | — |

### 동시 구매 (spike, 100명)

| 지표 | PESSIMISTIC | REDIS |
| :--- | :--- | :--- |
| 성공 / 409 | | |
| 구매 p95 응답 | | |
| 끝난 뒤 매물 상태 | | |
| 원장 대사 (`GET /api/admin/ledger/audit`) | | |

### 일반 트래픽 (ramp)

| 지표 | 값 |
| :--- | :--- |
| 최대 VU | |
| 처리량 (req/s) | |
| 목록 p95 | |
| 랭킹 p95 | |
| 구매 p95 | |
| 에러율 | |

## 참고: JUnit 동시성 테스트에서 본 시간 (성능 측정 아님)

100명 동시 구매 테스트 (H2 + jedis-mock, 개발 PC) — PESSIMISTIC 42ms / 55ms, REDIS 1,839ms / 102ms (1차 / 2차).
같은 코드가 실행마다 크게 흔들렸으므로 성능 근거로 쓰지 않는다. 자세한 해석은 [design.md](design.md#테스트에서-본-시간--성능-측정-아님).

## 측정 팁

- 시나리오마다 3번 이상 돌려 **중간값**을 쓴다.
- `k6 run --summary-export=docs/results/spike-redis.json k6/spike.js` 처럼 원본 결과를 파일로 남겨 근거로 쓴다.
- 목표에 못 미쳐도 그대로 적고, 원인과 시도한 것을 [troubleshooting.md](troubleshooting.md) 에 남긴다. 그게 더 좋은 포트폴리오다.
