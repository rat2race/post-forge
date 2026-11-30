- 회차 폴더: 20261130-1218-deep3-B2-r2 (B2, 커밋 1790dea9, 본 회차 1회, DRY 없음: 측정 134초·준비 20초)
- sha256.txt가 ~/runs/20261130-deep3-harness/SHA256SUMS와 같음(cmp 일치, 실행 전 sha256sum -c도 7개 파일 모두 OK).
- app 이미지 ID: containers-start.txt에서 sha256:caf0c725be5957154fd17520e22782435451c5141574f54d918c2c6c4622ef08이고, 6개 시나리오 before/after 12건 모두 같음. restarts=0, oom=false. (B2-r1의 bfa50786…와는 다르다. 요청에 적힌 대로 같은 커밋을 다시 빌드한 것이다.)
- problems.log 요약: 1건. login_attack의 앱 WARN 1460줄 = BadCredentials 240 + TOO_MANY_REQUESTS 1220이고, k6가 받은 401 240·429 1220과 같다. 앱 ERROR 0, PostgreSQL 오류 0, k6 exit 모두 0, 보내지 못한 요청 0.
- 관찰: login_attack에서 피해자 로그인 720건이 모두 429였다(맞는 비밀번호, 다른 IP). B2-r1과 같은 결과다. 측정 직후 계정 60개 모두에 auth:login:lock 키가 남아 있었다(TTL 161~163초).
- Mac 스왑 증가 여부는 확인받지 않았다(Mac 쪽에서 기록).

# 20261130-1218-deep3-B2-r2

label=B2-r2 scenarios=comment_0 comment_1k comment_10k delete_10k login_attack login_latency dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| comment_0 | comment_0 | 2011 | 0.00% | 13.08 | 13.81 | 16.71 | 17.42 | 20.86 (표본 부족) | 64.68 | 0 | 2026-11-30 12:20:05 | 2026-11-30 12:22:20 | 0 | 오류 없음 |
| comment_1k | comment_1k | 2011 | 0.00% | 10.94 | 11.56 | 13.97 | 15.22 | 18.86 (표본 부족) | 78.67 | 0 | 2026-11-30 12:23:46 | 2026-11-30 12:26:00 | 0 | 오류 없음 |
| comment_10k | comment_10k | 2010 | 0.00% | 9.75 | 10.17 | 11.91 | 13.01 | 17.49 (표본 부족) | 82.73 | 0 | 2026-11-30 12:27:26 | 2026-11-30 12:29:40 | 0 | 오류 없음 |
| delete_10k | delete_10k | 200 | 0.00% | 119.57 | 118.63 | 127.97 | 133.49 (표본 부족) | 144.42 (표본 부족) | 145.19 | 0 | 2026-11-30 12:30:37 | 2026-11-30 12:31:13 | 0 | 오류 없음 |
| login_attack | attack | 740 | 100.00% | 390.90 | 7.90 | 1154.90 | 1268.28 (표본 부족) | 1455.25 (표본 부족) | 1774.02 | 0 | 2026-11-30 12:31:51 | 2026-11-30 12:34:11 | 0 | 1건 |
| login_attack | victim | 720 | 100.00% | 18.68 | 17.12 | 36.58 | 42.77 (표본 부족) | 51.04 (표본 부족) | 62.47 | 0 | 2026-11-30 12:31:51 | 2026-11-30 12:34:11 | 0 | 1건 |
| login_latency | login_latency | 2011 | 0.00% | 55.77 | 55.44 | 57.48 | 58.78 | 62.37 (표본 부족) | 78.09 | 0 | 2026-11-30 12:35:11 | 2026-11-30 12:37:24 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| comment_0 | comment_201 | 2011 |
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

전체 호출 8044회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.263 | 529.6 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.080 | 160.0 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.034 | 68.1 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 4.0 | 0 | `BEGIN` |

### comment_1k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 8044회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.308 | 620.4 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.079 | 159.4 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.036 | 73.1 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 4.1 | 0 | `BEGIN` |

### comment_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 8040회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2010 | 0.316 | 634.9 | 2010 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2010 | 0.079 | 159.3 | 2010 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2010 | 0.036 | 71.5 | 2010 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2010 | 0.002 | 4.2 | 0 | `BEGIN` |

### delete_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 1600회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 400 | 0.013 | 5.3 | 400 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 400 | 0.005 | 2.1 | 0 | `BEGIN READ ONLY` |
| 200 | 114.889 | 22977.8 | 200 | `delete from posts where id=$1` |
| 200 | 0.014 | 2.9 | 200 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 200 | 0.002 | 0.5 | 0 | `delete from post_tags where post_id=$1` |
| 200 | 0.000 | 0.0 | 0 | `BEGIN` |

### login_attack pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 604회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 300 | 0.010 | 3.0 | 300 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 300 | 0.005 | 1.5 | 0 | `BEGIN READ ONLY` |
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
| 2011 | 0.009 | 17.6 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_0.role,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 …` |
| 2011 | 0.004 | 7.4 | 0 | `BEGIN READ ONLY` |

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
