## 회차 확인 (덧붙임)

- 회차 폴더: `20261130-1238-deep3-B3-r2` (라벨 B3-r2, 본 회차, DRY 없음: 측정 134초·준비 20초, 시나리오 login_attack → login_latency)
- `sha256.txt` vs `~/runs/20261130-deep3-harness/SHA256SUMS`: 같음(7개 파일 모두 일치, 실행 전 `sha256sum -c`도 OK)
- app 이미지 ID: `sha256:eedd99adfd39e70911bc8591bf3ad10f7dce042e5f7e9bacf497fe2973f8a562`. containers-start.txt와 login_attack·login_latency의 before/after 모두 같음. restarts=0, oom=false
- problems.log 요약: 1건. login_attack 앱 WARN 980줄 = BadCredentialsException 640(401 640건과 일치) + TOO_MANY_REQUESTS 340(429 340건과 일치). 공격 시나리오의 의도된 응답이라 이상 아님. app ERROR 0줄, postgres error 0줄. login_latency 오류 없음.
- 실패율 login_attack attack 100%·victim 33.33%는 설계상 응답(공격은 401/429, 피해자 C 240건 429). B3-r1과 상태 코드별 개수가 모두 같음.

# 20261130-1238-deep3-B3-r2

label=B3-r2 scenarios=login_attack login_latency dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| login_attack | attack | 740 | 100.00% | 854.07 | 742.41 | 1385.20 | 2229.05 (표본 부족) | 2413.70 (표본 부족) | 2577.50 | 0 | 2026-11-30 12:39:25 | 2026-11-30 12:41:45 | 0 | 1건 |
| login_attack | victim | 720 | 33.33% | 485.76 | 658.78 | 779.38 | 832.54 (표본 부족) | 850.95 (표본 부족) | 856.15 | 0 | 2026-11-30 12:39:25 | 2026-11-30 12:41:45 | 0 | 1건 |
| login_latency | login_latency | 2010 | 0.00% | 56.72 | 56.29 | 58.50 | 59.75 | 64.23 (표본 부족) | 127.77 | 0 | 2026-11-30 12:42:45 | 2026-11-30 12:44:59 | 0 | 오류 없음 |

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
| 1220 | 0.012 | 14.7 | 1220 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 1220 | 0.007 | 8.3 | 0 | `BEGIN READ ONLY` |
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
| 2010 | 0.004 | 8.4 | 0 | `BEGIN READ ONLY` |

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- login_attack: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- login_latency: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0

## problems.log

```
login_attack | 앱 WARN 로그 980줄 | login_attack/app.log [사후집계]
```
