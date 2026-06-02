# MVP baseline performance runbook

이 문서는 Redis를 제거한 순수 MVP 기준 성능을 반복 측정하고 비교하기 위한 기록 규칙이다.

## Baseline scope

- Application profile: local Spring Boot `:app:bootRun`
- Infrastructure: PostgreSQL only
- Excluded: Redis, external object storage, AI/vector/search workers, monitoring exporters
- Test tools: Bruno API smoke, k6 API unit scripts, k6 mixed traffic, k6 traffic surge
- Report root: `docs/performance/manual-runs/<run-id>/`

## Run ID

Run ID는 시작 시각과 목적을 함께 적는다.

```text
YYYYMMDD-HHMMSS-mvp-baseline
YYYYMMDD-HHMMSS-mvp-surge
YYYYMMDD-HHMMSS-mvp-api-unit
```

예시:

```bash
RUN_ID="$(date +%Y%m%d-%H%M%S)-mvp-baseline"
```

## Environment snapshot

각 run summary에는 아래 값을 반드시 남긴다.

| Item | Required value |
|---|---|
| Git branch | `git branch --show-current` |
| Git commit | `git rev-parse --short HEAD` |
| Dirty state | `git status --short` 요약 |
| Java version | `java -version` 첫 줄 |
| PostgreSQL image/version | `docker ps --filter name=postforge-db` 또는 `SELECT version()` |
| Redis state | `not used` |
| App command | 예: `./gradlew :app:bootRun` |
| DB schema policy | 예: `spring.jpa.hibernate.ddl-auto=create` |
| Seed data | account/post/comment 개수와 생성 방법 |

## Recommended sequence

1. Smoke: API 계약과 인증 흐름이 살아 있는지 확인한다.
2. API unit k6: API별 지연시간과 병목 후보를 분리한다.
3. Mixed realistic k6: 읽기 중심 평시 트래픽과 낮은 비율의 쓰기 트래픽을 같이 본다.
4. Traffic surge k6: 검색 급증, 핫 게시글 조회, 쓰기 급증이 겹칠 때 tail latency를 본다.

## Commands

Smoke and API unit run은 `setup/` wrapper가 report 경로를 만든다.

```bash
RUN_ID="$(date +%Y%m%d-%H%M%S)-mvp-baseline"
REPORT_DIR="docs/performance/manual-runs/${RUN_ID}"

BASE_URL=http://localhost:8080 \
K6_RUN_ID="${RUN_ID}" \
K6_REPORT_ROOT=docs/performance/manual-runs \
./setup/run-k6 manual/performance --scenario local-realistic
```

Surge profile:

```bash
RUN_ID="$(date +%Y%m%d-%H%M%S)-mvp-surge"

BASE_URL=http://localhost:8080 \
K6_RUN_ID="${RUN_ID}" \
K6_REPORT_ROOT=docs/performance/manual-runs \
./setup/run-k6 manual/traffic-surge-template --scenario traffic-surge
```

인증 쓰기 트래픽을 포함할 때는 짧은 수명의 로컬 access token만 환경변수로 넘긴다.

```bash
PERF_ACCESS_TOKEN="$PERF_ACCESS_TOKEN" \
BASE_URL=http://localhost:8080 \
K6_RUN_ID="${RUN_ID}" \
K6_REPORT_ROOT=docs/performance/manual-runs \
./setup/run-k6 manual/traffic-surge-template --scenario traffic-surge
```

## Metrics to record

| Metric | Why it matters |
|---|---|
| `checks` pass rate | HTTP status 외 실제 응답 계약 검증 |
| `http_req_failed` | 장애율과 4xx/5xx 급증 감지 |
| overall `p95`, `p99`, max | 평균보다 사용자 체감과 병목 발견에 유리 |
| endpoint-tagged `p95`, `p99` | API별 병목 분리 |
| `http_reqs`, req/s | 처리량 비교 |
| iterations and interrupted iterations | 테스트가 정상 종료됐는지 확인 |
| VUs and max VUs | 같은 부하 조건인지 확인 |

## Summary file format

각 run 디렉터리에 `README.md`를 만들고 아래 순서로 쓴다.

```text
# <run-id>

## Scope
- Redis: not used
- Target:
- App command:
- Git:
- Seed data:

## Load
- Scenario:
- VUs:
- Duration:
- Think time:

## Result
- Pass/fail:
- Requests:
- Checks:
- Failure rate:
- p95 / p99 / max:

## Endpoint timing
| Endpoint | count | avg | p95 | p99 | max |

## Findings
- Bottleneck:
- Regression compared with previous run:
- Follow-up:

## Artifacts
- k6 Markdown:
- k6 summary JSON:
- k6 log:
- smoke/API unit report:
```

## Comparison rule

성능 비교는 같은 데이터셋과 같은 VU/think-time 조건끼리만 한다. 코드 변경 전후 비교는 아래 세 가지를 함께 본다.

- p95/p99 변화율
- 실패율 변화
- 같은 VU에서 req/s 변화

단일 로컬 결과는 절대 성능값보다 회귀 탐지용 baseline으로 취급한다.
