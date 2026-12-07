// 시나리오 2: 매물 1개에 BUYERS명이 "동시에" 구매 버튼을 누른다 (초과 판매 검증)
//   k6 run k6/spike.js
//   k6 run -e BUYERS=200 k6/spike.js
// 통과 조건: 성공(purchase_ok)은 정확히 1건, 나머지는 409. 끝나고 매물 상태는 SOLD.
// 서버를 LISTING_LOCK_STRATEGY=PESSIMISTIC / REDIS 로 각각 띄워 두 번 돌리면 락 전략을 비교할 수 있다.
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { BASE_URL, charge, createUser, itemIdByName, purchase, randomKey, registerListing } from './common.js';

const BUYERS = Number(__ENV.BUYERS || 100);

const purchaseOk = new Counter('purchase_ok');
const purchaseRejected = new Counter('purchase_rejected');

export const options = {
  setupTimeout: '600s',
  scenarios: {
    rush: {
      executor: 'per-vu-iterations',
      vus: BUYERS,
      iterations: 1,
      maxDuration: '1m',
    },
  },
  thresholds: {
    purchase_ok: ['count==1'],
    http_req_failed: ['rate==0'],
  },
};

export function setup() {
  const seller = createUser('spike-seller');
  const listingId = registerListing(seller, itemIdByName('롱소드'), 1, 3_000);
  const buyers = [];
  for (let i = 0; i < BUYERS; i++) {
    const buyer = createUser('spike-buyer');
    charge(buyer, 10_000);
    buyers.push(buyer);
  }
  return { listingId, buyers };
}

export default function (data) {
  const buyer = data.buyers[__VU - 1];
  const res = purchase(buyer, data.listingId, randomKey());
  check(res, { '200 또는 409': (r) => r.status === 200 || r.status === 409 });
  if (res.status === 200) {
    purchaseOk.add(1);
  } else {
    purchaseRejected.add(1);
  }
}

export function teardown(data) {
  const res = http.get(`${BASE_URL}/api/listings/${data.listingId}`);
  check(res, { '매물 상태는 SOLD': (r) => r.json('status') === 'SOLD' });
}
