## 회차 확인 (덧붙임)

- 회차 폴더: `20261130-1141-deep3-B3-r1`
- `sha256.txt` 와 `~/runs/20261130-deep3-harness/SHA256SUMS`: 같음(7개 파일 모두 일치, 원본 하네스도 `sha256sum -c` OK)
- app 이미지 ID: `sha256:c255ec1dec2c34fa3667683a28c0b91c22c9fefab522e61512132a355a6a9765` — containers-start 및 두 시나리오의 before/after 모두 같음, restarts=0, oom=false
- problems.log 요약: 1건. login_attack 앱 WARN 980줄 = BadCredentials 640 + TOO_MANY_REQUESTS 340으로, k6가 받은 401 640·429 340과 일치(의도된 공격 응답). app ERROR/예외 0, PostgreSQL 오류 0, k6 exit 0, 보내지 못한 요청 0.
- 참고: 피해자 C 그룹(1841~1860, 다른 IP에서 맞는 비밀번호) 240건 전부 429. A·B 피해자는 240건씩 전부 200.

# 20261130-1141-deep3-B3-r1

label=B3-r1 scenarios=login_attack login_latency dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| login_attack | attack | 740 | 100.00% | 853.00 | 734.53 | 1343.61 | 2368.32 (표본 부족) | 2643.12 (표본 부족) | 2956.61 | 0 | 2026-11-30 11:42:18 | 2026-11-30 11:44:39 | 0 | 1건 |
| login_attack | victim | 720 | 33.33% | 479.38 | 653.93 | 770.64 | 837.68 (표본 부족) | 844.60 (표본 부족) | 849.39 | 0 | 2026-11-30 11:42:18 | 2026-11-30 11:44:39 | 0 | 1건 |
| login_latency | login_latency | 2010 | 0.00% | 56.39 | 55.90 | 57.93 | 59.13 | 63.29 (표본 부족) | 90.28 | 0 | 2026-11-30 11:45:39 | 2026-11-30 11:47:53 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| login_attack | atkA_401 | 80 |
| login_attack | atkA_429 | 20 |
| login_attack | atkB_401 | 240 |
| login_attack | atkC_401 | 320 |
| login_attack | atkC_429 | 80 |
| login_attack | vicA_200 | 240 |
| login_attack | vicB_200 | 240 |
| login_attack | vicC_429 | 240 |
| login_latency | login_200 | 2010 |

### login_attack pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 2448회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 1220 | 0.013 | 15.8 | 1220 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 1220 | 0.008 | 9.9 | 0 | `BEGIN READ ONLY` |
| 8 | 0.000 | 0.0 | 0 | `COMMIT` |

### login_attack 측정 직후 Redis 키 종류별 개수 (`login_attack/login-keys.txt`에 값·TTL 원본)

| 키 모양 | 개수 |
|---|---:|
| `auth:login:fail:{u}` | 60 |
| `auth:login:fail:{u}:{ip}` | 160 |
| `auth:login:lock:{u}` | 20 |
| `auth:login:lock:{u}:{ip}` | 100 |
| `auth:login:rate:ip:{ip}` | 40 |
| `auth:login:rate:user:{u}:{ip}` | 40 |

### login_latency pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 4020회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2010 | 0.010 | 19.4 | 2010 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 2010 | 0.004 | 8.7 | 0 | `BEGIN READ ONLY` |

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- login_attack: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- login_latency: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0

## problems.log

```
login_attack | 앱 WARN 로그 980줄 | login_attack/app.log [사후집계]
```
