## 회차 확인 (덧붙임)

- 회차 폴더: 20261130-1246-deep3-B1-r1-redo
- sha256.txt vs ~/runs/20261130-deep3-harness/SHA256SUMS: 같음 (cmp 일치)
- app 이미지 ID: containers-start.txt sha256:4da8acb446f90efaaedb22b22c46e193516df1edce8c3a4e456cb953611d6568, 4개 시나리오 before/after 모두 같음 (restarts=0, oom=false)
- problems.log: 요청 오류 없음. 사후 확인에서 1건 추가: comment_0 측정 끝 k6 Prometheus 출력 stale 표시 실패(HTTP 400), k6 exit 0

# 20261130-1246-deep3-B1-r1-redo

label=B1-r1-redo scenarios=post_create race comment_0 comment_1k dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| post_create | post_create | 2011 | 0.00% | 12.96 | 13.60 | 16.52 | 17.79 | 22.50 (표본 부족) | 66.65 | 0 | 2026-11-30 12:47:46 | 2026-11-30 12:49:59 | 0 | 오류 없음 |
| race | race_post | 3000 | 0.00% | 23.43 | 20.64 | 40.91 | 49.09 | 74.43 (표본 부족) | 139.83 | 0 | 2026-11-30 12:50:55 | 2026-11-30 12:51:00 | 0 | 오류 없음 |
| race | race_comment | 3000 | 0.00% | 26.72 | 23.22 | 44.09 | 52.65 | 106.67 (표본 부족) | 211.96 | 0 | 2026-11-30 12:50:55 | 2026-11-30 12:51:00 | 0 | 오류 없음 |
| race | race_nick | 1000 | 0.00% | 31.98 | 28.47 | 47.61 | 57.26 (표본 부족) | 106.14 (표본 부족) | 190.83 | 0 | 2026-11-30 12:50:55 | 2026-11-30 12:51:00 | 0 | 오류 없음 |
| comment_0 | comment_0 | 2011 | 0.00% | 9.69 | 10.31 | 11.70 | 12.23 | 14.26 (표본 부족) | 53.96 | 0 | 2026-11-30 12:52:10 | 2026-11-30 12:54:23 | 0 | 오류 없음 |
| comment_1k | comment_1k | 2011 | 0.00% | 19.08 | 20.76 | 23.34 | 24.21 | 27.54 (표본 부족) | 32.87 | 0 | 2026-11-30 12:55:49 | 2026-11-30 12:58:02 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| post_create | post_201 | 2011 |
| race | comment_201 | 3000 |
| race | nick_204 | 1000 |
| race | post_201 | 3000 |
| comment_0 | comment_201 | 2011 |
| comment_1k | comment_201 | 2011 |

### post_create pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 6033회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.330 | 663.9 | 2011 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.082 | 164.1 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.002 | 4.0 | 0 | `BEGIN` |

### race pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 30004회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 7000 | 0.000 | 2.0 | 0 | `BEGIN` |
| 6000 | 0.266 | 1597.4 | 6000 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 3000 | 0.090 | 270.7 | 3000 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.080 | 241.0 | 3000 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.008 | 24.3 | 5906 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 3000 | 0.007 | 21.9 | 3000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |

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
| 2011 | 0.266 | 535.3 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.076 | 153.6 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.049 | 98.7 | 3544 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.034 | 68.4 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 4.2 | 0 | `BEGIN` |

### comment_1k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 10055회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 2.027 | 4076.8 | 2023142 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.259 | 520.8 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.077 | 155.8 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.036 | 72.1 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 3.9 | 0 | `BEGIN` |

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- post_create: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- race: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- comment_0: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- comment_1k: accounts,posts,comments,posts_10k,posts_1k=2000,1000,2200000,200,200

## problems.log

```
오류 없음
```
