// k6 공통 도우미. 테스트 유저의 비밀번호는 실행할 때마다 무작위로 만든다. (코드에 고정 비밀번호 없음)
import http from 'k6/http';
import { fail } from 'k6';

export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const JSON_TYPE = { 'Content-Type': 'application/json' };

export function randomToken(length) {
  let token = '';
  while (token.length < length) {
    token += Math.random().toString(36).slice(2);
  }
  return token.slice(0, length);
}

/** 요청마다 새 Idempotency-Key (최대 64자) */
export function randomKey() {
  return `${__VU}-${__ITER}-${Date.now()}-${randomToken(8)}`;
}

function expectStatus(res, expected, what) {
  if (res.status !== expected) {
    fail(`${what} 실패: ${res.status} ${res.body}`);
  }
  return res;
}

function authHeaders(user, extra = {}) {
  return { ...JSON_TYPE, Authorization: `Bearer ${user.accessToken}`, ...extra };
}

/** 가입 + 로그인. 가입하면 시작 아이템(포션 10, 가죽 방패 2, 롱소드 1)이 들어온다. */
export function createUser(prefix) {
  const unique = randomToken(8);
  const email = `${prefix}-${unique}@k6.local`;
  const password = `pw-${randomToken(20)}`;
  const nickname = `k6_${unique}`;

  expectStatus(http.post(`${BASE_URL}/api/auth/signup`, JSON.stringify({ email, password, nickname }),
    { headers: JSON_TYPE, tags: { name: 'signup' } }), 201, '회원가입');
  const login = expectStatus(http.post(`${BASE_URL}/api/auth/login`, JSON.stringify({ email, password }),
    { headers: JSON_TYPE, tags: { name: 'login' } }), 200, '로그인');
  return { accessToken: login.json('accessToken') };
}

export function charge(user, amount) {
  expectStatus(http.post(`${BASE_URL}/api/wallet/charge`, JSON.stringify({ amount }),
    { headers: authHeaders(user), tags: { name: 'charge' } }), 200, '충전');
}

export function itemIdByName(name) {
  const res = expectStatus(http.get(`${BASE_URL}/api/items`, { tags: { name: 'items' } }), 200, '아이템 목록');
  const item = res.json().find((it) => it.name === name);
  if (!item) {
    fail(`아이템이 없습니다: ${name}`);
  }
  return item.itemId;
}

export function registerListing(user, itemId, quantity, price) {
  const res = expectStatus(http.post(`${BASE_URL}/api/listings`, JSON.stringify({ itemId, quantity, price }),
    { headers: authHeaders(user), tags: { name: 'register' } }), 201, '매물 등록');
  return res.json('listingId');
}

/** 200(성공)과 409(이미 팔림/락 대기 초과)는 "예상된 응답"으로 보고 http_req_failed에 넣지 않는다. */
export function purchase(user, listingId, idempotencyKey) {
  return http.post(`${BASE_URL}/api/listings/${listingId}/purchase`, null, {
    headers: authHeaders(user, { 'Idempotency-Key': idempotencyKey }),
    tags: { name: 'purchase' },
    responseCallback: http.expectedStatuses(200, 409),
  });
}
