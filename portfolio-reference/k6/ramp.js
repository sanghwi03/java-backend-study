// 시나리오 1 (기획서 ramp): 0→100 VU 1분, 100 VU 3분 유지. 읽기 위주 (목록 검색 60% · 랭킹 25% · 구매 15%)
//   k6 run k6/ramp.js
//   k6 run -e BASE_URL=http://localhost:8080 -e MAX_VUS=50 k6/ramp.js
// 아래 thresholds 숫자는 "목표치"다. 측정 결과는 docs/loadtest.md 표에 직접 기록한다.
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';
import { BASE_URL, charge, createUser, itemIdByName, purchase, randomKey, registerListing } from './common.js';

const MAX_VUS = Number(__ENV.MAX_VUS || 100);
const SELLERS = Number(__ENV.SELLERS || 10);
const BUYERS = Number(__ENV.BUYERS || 50);
const LISTINGS_PER_SELLER = 10; // 시작 아이템 포션 10개를 1개씩 올린다

const purchaseOk = new Counter('purchase_ok');
const purchaseConflict = new Counter('purchase_conflict');

export const options = {
  setupTimeout: '300s',
  scenarios: {
    ramp: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '1m', target: MAX_VUS },
        { duration: '3m', target: MAX_VUS },
        { duration: '30s', target: 0 },
      ],
      gracefulRampDown: '10s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
    'http_req_duration{name:listings}': ['p(95)<300'],
    'http_req_duration{name:ranking}': ['p(95)<200'],
    'http_req_duration{name:purchase}': ['p(95)<500'],
  },
};

export function setup() {
  const potionId = itemIdByName('포션');
  const listingIds = [];
  for (let s = 0; s < SELLERS; s++) {
    const seller = createUser('seller');
    for (let i = 0; i < LISTINGS_PER_SELLER; i++) {
      listingIds.push(registerListing(seller, potionId, 1, 400 + Math.floor(Math.random() * 200)));
    }
  }
  const buyers = [];
  for (let b = 0; b < BUYERS; b++) {
    const buyer = createUser('buyer');
    charge(buyer, 1_000_000);
    buyers.push(buyer);
  }
  return { listingIds, buyers };
}

export default function (data) {
  const roll = Math.random();
  if (roll < 0.6) {
    const res = http.get(`${BASE_URL}/api/listings?keyword=${encodeURIComponent('포')}&sort=PRICE_ASC&size=20`,
      { tags: { name: 'listings' } });
    check(res, { '목록 200': (r) => r.status === 200 });
  } else if (roll < 0.85) {
    const res = http.get(`${BASE_URL}/api/rankings/top?limit=100`, { tags: { name: 'ranking' } });
    check(res, { '랭킹 200': (r) => r.status === 200 });
  } else {
    const buyer = data.buyers[(__VU - 1) % data.buyers.length];
    const listingId = data.listingIds[Math.floor(Math.random() * data.listingIds.length)];
    const res = purchase(buyer, listingId, randomKey());
    check(res, { '구매 200 또는 409': (r) => r.status === 200 || r.status === 409 });
    if (res.status === 200) {
      purchaseOk.add(1);
    } else if (res.status === 409) {
      purchaseConflict.add(1);
    }
  }
  sleep(0.5 + Math.random());
}
