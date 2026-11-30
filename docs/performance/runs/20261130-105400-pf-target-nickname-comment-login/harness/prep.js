import http from 'k6/http';

const BASE = 'http://pf-target:18080';
const FROM = Number(__ENV.FROM);
const COUNT = Number(__ENV.COUNT);
const U = (n) => 'bench' + String(n).padStart(4, '0');
const ip = (n) => `10.20.${Math.floor(n / 250) % 250}.${(n % 250) + 1}`;

export const options = {
  scenarios: { noop: { executor: 'shared-iterations', vus: 1, iterations: 1 } },
  setupTimeout: '300s',
};

export function setup() {
  const T = [];
  for (let s = 0; s < COUNT; s += 40) {
    const reqs = [];
    for (let i = s; i < Math.min(s + 40, COUNT); i++) {
      reqs.push(['POST', `${BASE}/api/auth/login`, JSON.stringify({ username: U(FROM + i), password: 'bench-pass' }),
        { headers: { 'Content-Type': 'application/json', 'X-Forwarded-For': ip(FROM + i) }, tags: { api: 'aux' }, timeout: '30s' }]);
    }
    http.batch(reqs).forEach((r) => T.push(r.status === 200 ? r.json('accessToken') : null));
  }
  const bad = T.filter((t) => !t).length;
  if (bad) console.warn(`SETUP_LOGIN_FAIL ${bad}`);
  return { T };
}

export default function () {}

export function handleSummary(data) {
  return {
    [__ENV.OUT]: JSON.stringify(data.setup_data),
    stdout: `PREP from=${FROM} count=${COUNT} tokens=${data.setup_data.T.filter((t) => t).length}\n`,
  };
}
