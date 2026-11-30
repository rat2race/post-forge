## 회차 확인 (측정 후 덧붙임)

- 회차 폴더: `20261130-1121-deep3-B2-r1` (B2, 커밋 1790dea9, 본 회차 1회, DRY 없음: 측정 134초·워밍업 20초)
- `sha256.txt` vs `~/runs/20261130-deep3-harness/SHA256SUMS`: 같음 (7개 파일 모두 일치, 실행 전 `sha256sum -c`도 OK)
- app 이미지 ID: `containers-start.txt`와 6개 시나리오의 before/after 모두 `sha256:bfa507864881bbc48c719206e375754eb0b5daef53869468f769e7601cd60047`. 재시작 0, OOM 없음.
- problems.log 요약: 1건. login_attack의 앱 WARN 1460줄 = BadCredentials 240 + TOO_MANY_REQUESTS(429) 1220. 응답 수(공격 740 + 피해자 720)와 같다. ERROR 로그·PostgreSQL 오류·k6 비정상 종료·보내지 못한 요청은 없다.
- 관찰: login_attack에서 피해자 로그인 720건이 모두 429였다(맞는 비밀번호, 다른 IP). 측정 직후 계정 60개 모두에 `auth:login:lock` 키가 남아 있었다(TTL 약 162초).

# 20261130-1121-deep3-B2-r1

label=B2-r1 scenarios=comment_0 comment_1k comment_10k delete_10k login_attack login_latency dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| comment_0 | comment_0 | 2010 | 0.00% | 13.47 | 14.20 | 17.21 | 18.21 | 21.40 (표본 부족) | 107.61 | 0 | 2026-11-30 11:22:18 | 2026-11-30 11:24:33 | 0 | 오류 없음 |
| comment_1k | comment_1k | 2011 | 0.00% | 11.01 | 11.71 | 13.75 | 14.87 | 18.38 (표본 부족) | 75.89 | 0 | 2026-11-30 11:25:59 | 2026-11-30 11:28:14 | 0 | 오류 없음 |
| comment_10k | comment_10k | 2010 | 0.00% | 10.03 | 10.41 | 12.29 | 13.39 | 17.66 (표본 부족) | 86.66 | 0 | 2026-11-30 11:29:39 | 2026-11-30 11:31:54 | 0 | 오류 없음 |
| delete_10k | delete_10k | 200 | 0.00% | 120.76 | 119.34 | 130.69 | 135.44 (표본 부족) | 147.21 (표본 부족) | 167.25 | 0 | 2026-11-30 11:32:49 | 2026-11-30 11:33:25 | 0 | 오류 없음 |
| login_attack | attack | 740 | 100.00% | 390.28 | 15.99 | 996.98 | 1024.32 (표본 부족) | 1098.73 (표본 부족) | 1251.37 | 0 | 2026-11-30 11:34:04 | 2026-11-30 11:36:25 | 0 | 1건 |
| login_attack | victim | 720 | 100.00% | 33.96 | 31.51 | 42.38 | 91.04 (표본 부족) | 101.14 (표본 부족) | 102.30 | 0 | 2026-11-30 11:34:04 | 2026-11-30 11:36:25 | 0 | 1건 |
| login_latency | login_latency | 2011 | 0.00% | 55.13 | 54.77 | 56.22 | 57.23 | 60.72 (표본 부족) | 101.67 | 0 | 2026-11-30 11:37:25 | 2026-11-30 11:39:39 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| comment_0 | comment_201 | 2010 |
| comment_1k | comment_201 | 2011 |
| comment_10k | comment_201 | 2010 |
| delete_10k | delete_204 | 200 |
| login_attack | atkA_401 | 80 |
| login_attack | atkA_429 | 20 |
| login_attack | atkB_401 | 80 |
| login_attack | atkB_429 | 160 |
| login_attack | atkC_401 | 80 |
| login_attack | atkC_429 | 320 |
| login_attack | vicA_429 | 240 |
| login_attack | vicB_429 | 240 |
| login_attack | vicC_429 | 240 |
| login_latency | login_200 | 2011 |

### comment_0 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 8040회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2010 | 0.262 | 525.7 | 2010 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2010 | 0.080 | 160.1 | 2010 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2010 | 0.037 | 74.7 | 2010 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2010 | 0.002 | 4.1 | 0 | `BEGIN` |

### comment_1k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 8044회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.303 | 610.3 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.080 | 161.5 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.036 | 72.3 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 4.0 | 0 | `BEGIN` |

### comment_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 8040회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2010 | 0.315 | 632.3 | 2010 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2010 | 0.080 | 161.0 | 2010 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2010 | 0.037 | 73.9 | 2010 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2010 | 0.002 | 4.2 | 0 | `BEGIN` |

### delete_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 1600회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 400 | 0.013 | 5.1 | 400 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 400 | 0.005 | 2.1 | 0 | `BEGIN READ ONLY` |
| 200 | 115.093 | 23018.7 | 200 | `delete from posts where id=$1` |
| 200 | 0.014 | 2.8 | 200 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 200 | 0.003 | 0.5 | 0 | `delete from post_tags where post_id=$1` |
| 200 | 0.000 | 0.0 | 0 | `BEGIN` |

### login_attack pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 604회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 300 | 0.009 | 2.7 | 300 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 300 | 0.005 | 1.6 | 0 | `BEGIN READ ONLY` |
| 4 | 0.000 | 0.0 | 0 | `COMMIT` |

### login_attack 측정 직후 Redis 키 종류별 개수 (`login_attack/login-keys.txt`에 값·TTL 원본)

| 키 모양 | 개수 |
|---|---:|
| `auth:login:fail:{u}` | 60 |
| `auth:login:lock:{u}` | 60 |

### login_latency pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 4022회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.008 | 16.3 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 2011 | 0.003 | 6.7 | 0 | `BEGIN READ ONLY` |

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- comment_0: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- comment_1k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200
- comment_10k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200
- delete_10k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200
- login_attack: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- login_latency: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0

## problems.log

```
login_attack | 앱 WARN 로그 1460줄 | login_attack/app.log [사후집계]
```
