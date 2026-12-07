// 시나리오 3 (기획서 ranking): 랭킹 TOP 100 조회만 초당 RATE번 — Redis ZSET vs DB 직접 집계(GROUP BY) 비교
//   k6 run k6/ranking.js
//   k6 run -e RATE=200 k6/ranking.js
// - 원장(trade_logs)이 적으면 DB도 빠르다. ramp.js를 몇 번 돌려 거래를 쌓은 뒤 비교해야 의미가 있다.
// - 두 시나리오는 겹치지 않게 차례로 돈다. 결과는 ranking_redis_ms / ranking_db_ms 로 나온다.
// - 서버가 목표 속도를 못 따라가면 k6가 dropped_iterations 를 센다. 그것도 그대로 기록할 결과다.
import http from 'k6/http';
import { check } from 'k6';
import { Trend } from 'k6/metrics';
import { BASE_URL } from './common.js';

const RATE = Number(__ENV.RATE || 500);
const redisLatency = new Trend('ranking_redis_ms', true);
const databaseLatency = new Trend('ranking_db_ms', true);

const arrival = {
  executor: 'constant-arrival-rate',
  rate: RATE,
  timeUnit: '1s',
  duration: '1m',
  preAllocatedVUs: 50,
  maxVUs: 300,
};

export const options = {
  scenarios: {
    redis: { ...arrival, exec: 'redisTop' },
    database: { ...arrival, exec: 'databaseTop', startTime: '1m10s' },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
  },
};

export function redisTop() {
  const res = http.get(`${BASE_URL}/api/rankings/top?limit=100`, { tags: { name: 'ranking-redis' } });
  check(res, { 'redis 200': (r) => r.status === 200 });
  redisLatency.add(res.timings.duration);
}

export function databaseTop() {
  const res = http.get(`${BASE_URL}/api/rankings/top/db?limit=100`, { tags: { name: 'ranking-db' } });
  check(res, { 'db 200': (r) => r.status === 200 });
  databaseLatency.add(res.timings.duration);
}
