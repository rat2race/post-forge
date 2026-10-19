# 성능 리포트

## 현재 상태

2026-10-19에 게시판을 단일 모듈로 다시 짰다([ADR-009](../decisions/adr-009-single-module-board.md)). 아래 보관된 실행과 [results.md](./results.md)는 모두 이전 구조(7개 모듈, Redis 조회수 버퍼)를 잰 기록이라 지금 코드의 수용량으로 해석하지 않는다. 새 구조의 기준 측정은 아직 없다.

## 문서와 저장 위치

| 역할 | 위치 |
|---|---|
| 실행 기록 | [runs/](./runs/) — 실행마다 디렉터리 하나 |
| 이전 구조의 비교·원인 분석 | [results.md](./results.md) |
| 서버 환경 기록(2026-06-17) | [prod-environment-spec.md](./prod-environment-spec.md) |

## 보관된 실행 (이전 구조)

| 실행 | 내용 | 해석 범위 |
|---|---|---|
| [2026-03-10 guest mixed](./runs/20260310-160406-guest-mixed/) | 로그인·읽기 혼합 | Oracle ARM의 초기 CPU 병목 |
| [2026-03-10 guest split](./runs/20260310-162722-guest-split/) | 로그인·읽기 시나리오 분리 | 요청 구성 변경에 따른 병목 분리 |
| [2026-03-11 auth CRUD](./runs/20260311-171731-auth-crud/) | 인증 후 CRUD | 당시 인증·쓰기 경로의 실행 기록 |
| [2026-03-12 N+1 개선](./runs/20260312-105320-guest-n1-fix/) | 조회 쿼리 개선 후 재측정 | 개선 전후 비교 근거 |
| [2026-03-13 batch size](./runs/20260313-163011-guest-batch-size/) | batch fetch 설정 후 재측정 | 조회 성능 후속 비교 |
| [2026-04-09 Redis 조회수](./runs/20260409-post-cache/) | 상세·목록 before/after | 상세 개선과 목록 악화를 함께 보존 |
| [2026-05-04 prod smoke](./runs/20260504-160737-prod-smoke/) | 자동 생성 k6 리포트 | commit·리소스 관측이 빠진 당시 실행 기록 |
| [2026-05-12 local smoke](./runs/20260512-140100-smoke/run-summary.md) | k6·Bruno public/auth | 로컬 기능·응답 확인 |
| [2026-08-21 local baseline](./runs/20260821-004500-local-baseline/run-summary.md) | 분야 필터·데일리 도입 후 조회 측정 | M-series 로컬 환경, LLM은 mock |

`runs/`의 endpoint·스크립트·migration 이름은 실행 당시 값이다. 측정 원문은 다시 쓰지 않는다.

## 새 실행 기록

```text
docs/performance/runs/YYYYMMDD-HHMMSS-<시나리오>/
  run-summary.md
  summary.json      # k6 --summary-export
  *.png             # Grafana 캡처
```

`run-summary.md`에 남기는 값:

- 목적과 결론
- commit SHA, 컨테이너 CPU·메모리 상한, 커넥션 풀 크기, 데이터 규모
- k6 스크립트, VUs, duration
- 요청 수, 실패율, RPS, 지연 p50/p90/p95/p99/max
- 같은 시간 구간의 CPU·메모리, HikariCP 사용·대기 커넥션, `pg_stat_statements` 상위 쿼리, 잠금 대기
- 다음 조치

## 제외할 값

- Authorization header, cookie, token
- 요청·응답 body 원문
- 운영 DB 데이터나 사용자 식별자
- 내부 IP, 비공개 domain, 계정명

URL은 필요하면 `http://10.x.x.x:8080 -> private-prod`처럼 가린다.
