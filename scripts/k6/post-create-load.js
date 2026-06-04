import http from "k6/http";
import { check, sleep } from "k6";
import { Counter } from "k6/metrics";
import { ACCESS_TOKEN, BASE_URL } from "./env.js";

// 대상 API가 실제로 호출됐는지, 성공 응답이 하나 이상 나왔는지 확인하기 위한 custom counter입니다.
const targetTransactions = new Counter("post_create_target_transactions");
const successfulTransactions = new Counter("post_create_successful_transactions");

// API별 고정값은 각 스크립트 안에 두고, 공통 실행 환경값만 env.js에서 가져옵니다.
const POST_CREATE_PATH = "/posts";
const API_NAME = `POST ${POST_CREATE_PATH}`;

// 짧은 로컬 부하 프로필입니다. 사용자를 늘리고, 유지하고, 다시 줄이는 흐름입니다.
const stages = [
  { duration: "30s", target: 10 },
  { duration: "1m", target: 100 },
  { duration: "1m", target: 100 },
  { duration: "30s", target: 0 },
];

export const options = {
  scenarios: {
    post_create_load: {
      // k6는 stages 동안 활성 VU마다 runTarget()을 반복 실행합니다.
      executor: "ramping-vus",
      exec: "runTarget",
      stages,
      gracefulStop: "30s",
      gracefulRampDown: "30s",
      tags: { traffic_profile: "post-create-load", traffic_type: "post-create" },
    },
  },
  thresholds: {
    // 전체 실패율과 check 통과율, API별 p95 지연시간, 호출/성공 counter를 검증합니다.
    checks: ["rate>0.95"],
    http_req_failed: ["rate<0.05"],
    [`http_req_duration{name:${API_NAME}}`]: ["p(95)<1500"],
    post_create_target_transactions: ["count>0"],
    post_create_successful_transactions: ["count>0"],
  },
  summaryTrendStats: ["avg", "med", "p(90)", "p(95)", "p(99)", "max"],
  userAgent: "PostForge-k6/post-create-load",
};

export function setup() {
  // 필수 실행값은 VU마다 반복해서 실패시키지 않고 테스트 시작 전에 한 번만 검증합니다.
  if (!ACCESS_TOKEN) {
    throw new Error("ACCESS_TOKEN을 설정한 뒤 실행하세요. 예: BASE_URL=https://api.iamrat.dev ACCESS_TOKEN=... k6 run scripts/k6/post-create-load.js");
  }
}

function payload() {
  // 반복 생성 요청이 같은 데이터를 재사용하지 않도록 VU/iteration/time을 포함합니다.
  const id = `${__VU}-${__ITER}-${Date.now()}`;

  return JSON.stringify({
    title: `k6 post ${id}`,
    content: `k6 post create load test content ${id}. This content is long enough for validation.`,
    summary: "k6 post create load test",
    tags: ["k6", "load"],
    category: "GENERAL",
  });
}

export function runTarget() {
  // 로그인이나 token refresh는 하지 않습니다. 실행 전에 access token을 명시적으로 넘깁니다.
  targetTransactions.add(1);

  const response = http.post(`${BASE_URL}${POST_CREATE_PATH}`, payload(), {
    headers: {
      Authorization: `Bearer ${ACCESS_TOKEN}`,
      "Content-Type": "application/json",
    },
    tags: { name: API_NAME, api: API_NAME },
  });

  const ok = check(response, {
    [`${API_NAME} returns 201`]: (res) => res.status === 201,
  });

  if (ok) {
    successfulTransactions.add(1);
  }

  sleep(1);
}
