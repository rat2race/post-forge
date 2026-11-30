import http from 'k6/http';
import exec from 'k6/execution';
import { sleep } from 'k6';
import { Counter } from 'k6/metrics';

const BASE = 'http://pf-target:18080';
const SCN = __ENV.SCN;
const WARM = __ENV.WARM === '1';
const DRY = __ENV.DRY === '1';
const DUR = Number(__ENV.DUR || 134);
const T = __ENV.TOKENS ? JSON.parse(open(__ENV.TOKENS)).T : [];
const J = JSON.stringify;
const CT = 'application/json';
const U = (n) => 'bench' + String(n).padStart(4, '0');
const ip = (a, n) => `10.${a}.${Math.floor(n / 250) % 250}.${(n % 250) + 1}`;

const RACE_ITER = DRY ? 2 : 100;
const DEL_N = WARM ? 10 : DRY ? 3 : 200;
const VICTIMS = DRY ? 1 : 20;
const VICTIM_TRIES = DRY ? 2 : 12;
const COMMENT_POSTS = { comment_0: [401, 600], comment_1k: [201, 200], comment_10k: [1, 200] };
const GROUPS = [
  { g: 'A', first: 1801, ips: 1, tries: 5 },
  { g: 'B', first: 1821, ips: 3, tries: 4 },
  { g: 'C', first: 1841, ips: 4, tries: 5 },
];

const CODES = [0, 200, 201, 204, 400, 401, 403, 404, 409, 429, 500];
const ROLES = ['post', 'comment', 'nick', 'delete', 'login', 'atkA', 'atkB', 'atkC', 'vicA', 'vicB', 'vicC'];
const C = {};
for (const r of ROLES) {
  for (const c of CODES) C[`${r}_${c}`] = new Counter(`st_${r}_${c}`);
  C[`${r}_other`] = new Counter(`st_${r}_other`);
}
const tally = (role, res) => (C[`${role}_${res.status}`] || C[`${role}_other`]).add(1);

const authed = (token, account, api, timeout = '10s') => ({
  headers: { 'Content-Type': CT, Authorization: `Bearer ${token}`, 'X-Forwarded-For': ip(20, account) },
  tags: { api },
  timeout,
});

const rate = (fn) => ({
  executor: 'constant-arrival-rate', rate: 15, timeUnit: '1s', duration: `${DUR}s`,
  preAllocatedVUs: 20, maxVUs: 100, exec: fn,
});

const SCENARIOS = {
  post_create: { s: { post_create: rate('postCreate') }, apis: ['post_create'] },
  comment_0: { s: { comment_0: rate('comment') }, apis: ['comment_0'] },
  comment_1k: { s: { comment_1k: rate('comment') }, apis: ['comment_1k'] },
  comment_10k: { s: { comment_10k: rate('comment') }, apis: ['comment_10k'] },
  login_latency: { s: { login_latency: rate('loginOk') }, apis: ['login_latency'] },
  delete_10k: {
    s: { delete_10k: { executor: 'per-vu-iterations', vus: 1, iterations: DEL_N, maxDuration: '60m', exec: 'del' } },
    apis: ['delete_10k'],
  },
  race: {
    s: { race: { executor: 'per-vu-iterations', vus: 10, iterations: RACE_ITER, maxDuration: '10m', exec: 'race' } },
    apis: ['race_post', 'race_comment', 'race_nick'],
  },
  login_attack: {
    s: {
      attack: { executor: 'per-vu-iterations', vus: 3 * VICTIMS, iterations: 1, maxDuration: '2m', exec: 'attack' },
      victim: { executor: 'per-vu-iterations', vus: 3 * VICTIMS, iterations: 1, startTime: '30s', maxDuration: '5m', exec: 'victim' },
    },
    apis: ['attack', 'victim'],
  },
};

const thresholds = {};
for (const a of SCENARIOS[SCN].apis) {
  thresholds[`http_req_duration{api:${a}}`] = ['max>=0'];
  thresholds[`http_req_failed{api:${a}}`] = ['rate>=0'];
  thresholds[`http_reqs{api:${a}}`] = ['count>=0'];
}

export const options = {
  scenarios: SCENARIOS[SCN].s,
  thresholds,
  batch: 10,
  batchPerHost: 10,
  discardResponseBodies: true,
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

export function postCreate() {
  const n = exec.scenario.iterationInTest;
  const r = http.post(`${BASE}/api/posts`,
    J({ title: `측정 글 ${n}`, content: '측정용 본문입니다. '.repeat(10), tags: [] }),
    authed(T[n % 600], (n % 600) + 1, SCN));
  tally('post', r);
}

export function comment() {
  const n = exec.scenario.iterationInTest;
  const [first, count] = COMMENT_POSTS[SCN];
  const r = http.post(`${BASE}/api/posts/${first + (n % count)}/comments`,
    J({ content: `측정 댓글 ${n}` }),
    authed(T[n % 600], (n % 600) + 1, SCN));
  tally('comment', r);
}

export function del() {
  const post = (WARM ? 391 : 1) + exec.scenario.iterationInTest;
  const login = http.post(`${BASE}/api/auth/login`, J({ username: U(post), password: 'bench-pass' }),
    { headers: { 'Content-Type': CT, 'X-Forwarded-For': ip(20, post) }, tags: { api: 'aux' }, timeout: '30s', responseType: 'text' });
  if (login.status !== 200) {
    console.warn(`DELETE_LOGIN_FAIL post=${post} status=${login.status}`);
    return;
  }
  const r = http.del(`${BASE}/api/posts/${post}`, null, authed(login.json('accessToken'), post, SCN, '300s'));
  tally('delete', r);
}

export function race() {
  const k = (exec.vu.idInTest - 1) * RACE_ITER + exec.vu.iterationInScenario;
  const a = 1001 + k;
  const p = (api) => authed(T[k], a, api, '30s');
  const target = 401 + (a % 600);
  const post = (i) => ['POST', `${BASE}/api/posts`, J({ title: `경쟁 글 ${a}-${i}`, content: '닉네임 경쟁 측정 본문입니다', tags: [] }), p('race_post')];
  const cmt = (i) => ['POST', `${BASE}/api/posts/${target}/comments`, J({ content: `경쟁 댓글 ${a}-${i}` }), p('race_comment')];
  const nick = ['PATCH', `${BASE}/api/user/account/nickname`, J({ nickname: `r${a}n` }), p('race_nick')];
  const reqs = [post(1), cmt(1), post(2), nick, cmt(2), post(3), cmt(3)];
  const roles = ['post', 'comment', 'post', 'nick', 'comment', 'post', 'comment'];
  http.batch(reqs).forEach((r, i) => tally(roles[i], r));
}

const victimOf = (k) => {
  const gi = Math.floor(k / VICTIMS);
  const j = k % VICTIMS;
  return { G: GROUPS[gi], gi, j, user: U(GROUPS[gi].first + j) };
};

export function attack() {
  const { G, gi, j, user } = victimOf(exec.scenario.iterationInTest);
  for (let s = 0; s < G.ips; s++) {
    for (let i = 0; i < G.tries; i++) {
      const r = http.post(`${BASE}/api/auth/login`, J({ username: user, password: 'wrong-pass' }),
        { headers: { 'Content-Type': CT, 'X-Forwarded-For': `10.90.${gi * 50 + j}.${s + 1}` }, tags: { api: 'attack' }, timeout: '10s' });
      tally(`atk${G.g}`, r);
    }
  }
}

export function victim() {
  const { G, gi, j, user } = victimOf(exec.scenario.iterationInTest);
  for (let i = 0; i < VICTIM_TRIES; i++) {
    const start = Date.now();
    const r = http.post(`${BASE}/api/auth/login`, J({ username: user, password: 'bench-pass' }),
      { headers: { 'Content-Type': CT, 'X-Forwarded-For': `10.91.${gi * 50 + j}.1` }, tags: { api: 'victim' }, timeout: '10s' });
    tally(`vic${G.g}`, r);
    if (i < VICTIM_TRIES - 1) sleep(Math.max(0, 10 - (Date.now() - start) / 1000));
  }
}

export function loginOk() {
  const n = exec.scenario.iterationInTest + (WARM ? 50000 : 0);
  const r = http.post(`${BASE}/api/auth/login`, J({ username: U((n % 2000) + 1), password: 'bench-pass' }),
    { headers: { 'Content-Type': CT, 'X-Forwarded-For': ip(40, n) }, tags: { api: SCN }, timeout: '10s' });
  tally('login', r);
}
