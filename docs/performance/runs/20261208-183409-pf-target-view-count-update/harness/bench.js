import http from 'k6/http';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';

// SCN: hot100 | hot400 | spread100 | spread400
// 측정: 반복 n(0~9,999)마다 계정 n+1이 글 하나를 처음 조회한다. 모든 요청이 첫 조회다.
//   hot: 1번 글, spread: 2~900번 글에 고르게.
// 워밍업: 901~1000번 글을 로그인 조회(측정과 겹치지 않는 계정·글 쌍) + 1~900번 글을 비로그인 조회(캐시·버퍼를 덥힘, 조회수는 안 셈).
const BASE = 'http://lima-pf-target.internal:18080';
const SCN = __ENV.SCN;
const WARM = __ENV.WARM === '1';
const DRY = __ENV.DRY === '1';
const RATE = WARM ? 100 : Number(SCN.replace(/\D/g, ''));
const N = DRY ? 400 : 10000;
const DUR = WARM ? 20 : N / RATE;
const T = JSON.parse(open(__ENV.TOKENS)).T;
const ip = (n) => `10.20.${Math.floor(n / 250) % 250}.${(n % 250) + 1}`;
const API = WARM ? 'warm' : SCN;

const CODES = [0, 200, 401, 404, 429, 500];
const C = {};
for (const c of CODES) C[c] = new Counter(`st_view_${c}`);
const other = new Counter('st_view_other');

const thresholds = {
  [`http_req_duration{api:${API}}`]: ['max>=0'],
  [`http_req_failed{api:${API}}`]: ['rate>=0'],
  [`http_reqs{api:${API}}`]: ['count>=0'],
};

export const options = {
  scenarios: {
    [API]: {
      executor: 'constant-arrival-rate', rate: RATE, timeUnit: '1s', duration: `${DUR}s`,
      preAllocatedVUs: Math.ceil(RATE / 4), maxVUs: RATE, exec: WARM ? 'warm' : 'view',
    },
  },
  thresholds,
  discardResponseBodies: true,
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

const get = (post, n, token) => http.get(`${BASE}/api/posts/${post}`, {
  headers: token ? { Authorization: `Bearer ${token}`, 'X-Forwarded-For': ip(n + 1) } : {},
  tags: { api: token ? API : 'aux' },
  timeout: '30s',
});

export function view() {
  const n = exec.scenario.iterationInTest;
  if (n >= N) return;
  const post = SCN.startsWith('hot') ? 1 : 2 + ((n * 7919) % 899);
  const r = get(post, n, T[n]);
  (C[r.status] || other).add(1);
}

export function warm() {
  const n = exec.scenario.iterationInTest;
  get(901 + (n % 100), n % 10000, T[n % 10000]);
  get(1 + (n % 900), n, null);
}
