<!-- 덧붙임 (측정 제어 VM, 2026-11-30) -->
- 회차 폴더: `20261130-1159-deep3-B1-r2` (본 회차, DRY 없음, 측정 134초·준비 20초)
- `sha256.txt` = `~/runs/20261130-deep3-harness/SHA256SUMS`: 같음 (7개 파일 모두 일치, 실행 전 `sha256sum -c` OK)
- app 이미지 ID: `sha256:8033f4aa75d9d98dc6ba0d30ef58383622e0b140673e059506348107e384f69c` (B1, 커밋 3a6c5e9f). containers-start.txt와 6개 시나리오의 before/after가 모두 같음, restarts=0, oom=false
- problems.log: 비어 있음(오류 없음). app.log·postgres.log에 error/exception/fatal 0건

# 20261130-1159-deep3-B1-r2

label=B1-r2 scenarios=post_create race comment_0 comment_1k comment_10k delete_10k dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| post_create | post_create | 2011 | 0.00% | 12.59 | 13.09 | 15.99 | 16.89 | 20.46 (표본 부족) | 107.61 | 0 | 2026-11-30 12:00:18 | 2026-11-30 12:02:32 | 0 | 오류 없음 |
| race | race_post | 3000 | 0.00% | 22.70 | 19.75 | 38.95 | 47.84 | 79.48 (표본 부족) | 156.52 | 0 | 2026-11-30 12:03:28 | 2026-11-30 12:03:33 | 0 | 오류 없음 |
| race | race_comment | 3000 | 0.00% | 26.16 | 22.34 | 43.85 | 53.20 | 115.26 (표본 부족) | 215.77 | 0 | 2026-11-30 12:03:28 | 2026-11-30 12:03:33 | 0 | 오류 없음 |
| race | race_nick | 1000 | 0.00% | 31.20 | 27.45 | 49.42 | 59.61 (표본 부족) | 113.11 (표본 부족) | 176.59 | 0 | 2026-11-30 12:03:28 | 2026-11-30 12:03:33 | 0 | 오류 없음 |
| comment_0 | comment_0 | 2011 | 0.00% | 9.72 | 10.22 | 11.56 | 12.23 | 13.61 (표본 부족) | 48.99 | 0 | 2026-11-30 12:04:43 | 2026-11-30 12:06:57 | 0 | 오류 없음 |
| comment_1k | comment_1k | 2011 | 0.00% | 18.50 | 20.19 | 23.52 | 25.03 | 30.89 (표본 부족) | 44.56 | 0 | 2026-11-30 12:08:23 | 2026-11-30 12:10:37 | 0 | 오류 없음 |
| comment_10k | comment_10k | 2010 | 0.00% | 30.42 | 29.01 | 35.28 | 37.90 | 48.96 (표본 부족) | 138.38 | 0 | 2026-11-30 12:12:03 | 2026-11-30 12:14:17 | 0 | 오류 없음 |
| delete_10k | delete_10k | 200 | 0.00% | 636.62 | 635.17 | 663.74 | 672.13 (표본 부족) | 696.61 (표본 부족) | 767.60 | 0 | 2026-11-30 12:15:15 | 2026-11-30 12:17:34 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| post_create | post_201 | 2011 |
| race | comment_201 | 3000 |
| race | nick_204 | 1000 |
| race | post_201 | 3000 |
| comment_0 | comment_201 | 2011 |
| comment_1k | comment_201 | 2011 |
| comment_10k | comment_201 | 2010 |
| delete_10k | delete_204 | 200 |

### post_create pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 6033회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.325 | 653.9 | 2011 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.081 | 162.3 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.002 | 4.0 | 0 | `BEGIN` |

### race pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 30004회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 7000 | 0.000 | 2.2 | 0 | `BEGIN` |
| 6000 | 0.282 | 1694.2 | 6000 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 3000 | 0.088 | 263.9 | 3000 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.084 | 253.4 | 3000 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.013 | 38.7 | 5956 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 3000 | 0.007 | 21.2 | 3000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |

### race 사후 DB 대조 (`race/race-check.txt`)

posts·comments 행: 항목|전체|현재 닉네임과 다름(stale)|옛 닉네임(=username)

```
changed_accounts|1000
posts|3000|0|0
comments|3000|0|0
accounts_with_stale|0
```

### comment_0 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 10055회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.269 | 540.4 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.075 | 151.7 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.036 | 73.0 | 3547 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.035 | 69.9 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 4.1 | 0 | `BEGIN` |

### comment_1k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 10055회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 2.017 | 4056.4 | 2023132 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.263 | 528.9 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.075 | 150.9 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.040 | 80.8 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 3.9 | 0 | `BEGIN` |

### comment_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 10050회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2010 | 6.418 | 12900.8 | 20112130 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2010 | 0.092 | 184.3 | 2010 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2010 | 0.026 | 51.6 | 2010 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2010 | 0.011 | 22.7 | 2010 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2010 | 0.000 | 1.0 | 0 | `BEGIN` |

### delete_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 2003800회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2000000 | 0.016 | 32660.1 | 2000000 | `delete from comments where id=$1` |
| 2000 | 0.015 | 30.6 | 0 | `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified_at,r1_0.modified_by,r1_0.nickname,r1_0.post_id,p2_0.id,p2_0.account_id,p2_0.con …` |
| 400 | 0.013 | 5.3 | 400 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 400 | 0.010 | 4.1 | 0 | `BEGIN READ ONLY` |
| 200 | 7.777 | 1555.4 | 2000000 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 200 | 0.517 | 103.3 | 200 | `delete from posts where id=$1` |

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- post_create: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- race: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- comment_0: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- comment_1k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200
- comment_10k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200
- delete_10k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200

## problems.log

```
오류 없음
```
