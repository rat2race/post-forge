## 회차 확인 (덧붙임)

- 회차 폴더: `20261130-1100-deep3-B1-r1`
- `sha256.txt`와 `~/runs/20261130-deep3-harness/SHA256SUMS` 비교: 같음 (7개 파일, 실행 전 `sha256sum -c`로도 모두 OK)
- app 이미지 ID: `containers-start.txt` = `sha256:bef6b894fcacc811e16aa436197ef52dc8cf3b099d1fdaa22fbb6679c697acb4`. 6개 시나리오의 containers-before·after에서 모두 같고, 재시작 0회, OOM 없음 (app 시작 시각 2026-11-30T02:00:00Z)
- problems.log 요약: 비어 있음 (오류 없음). 모든 상태 코드가 2xx, 보내지 못한 요청 0, k6 exit 0

# 20261130-1100-deep3-B1-r1

label=B1-r1 scenarios=post_create race comment_0 comment_1k comment_10k delete_10k dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| post_create | post_create | 2011 | 0.00% | 12.61 | 13.41 | 16.06 | 16.81 | 20.28 (표본 부족) | 40.14 | 0 | 2026-11-30 11:01:37 | 2026-11-30 11:03:52 | 0 | 오류 없음 |
| race | race_post | 3000 | 0.00% | 24.95 | 20.91 | 44.52 | 53.80 | 87.80 (표본 부족) | 207.19 | 0 | 2026-11-30 11:04:48 | 2026-11-30 11:04:52 | 0 | 오류 없음 |
| race | race_comment | 3000 | 0.00% | 28.63 | 23.77 | 47.74 | 57.94 | 163.09 (표본 부족) | 212.89 | 0 | 2026-11-30 11:04:48 | 2026-11-30 11:04:52 | 0 | 오류 없음 |
| race | race_nick | 1000 | 0.00% | 33.38 | 28.43 | 53.13 | 65.62 (표본 부족) | 131.98 (표본 부족) | 210.88 | 0 | 2026-11-30 11:04:48 | 2026-11-30 11:04:52 | 0 | 오류 없음 |
| comment_0 | comment_0 | 2011 | 0.00% | 9.98 | 10.51 | 11.98 | 12.51 | 14.72 (표본 부족) | 65.56 | 0 | 2026-11-30 11:06:03 | 2026-11-30 11:08:18 | 0 | 오류 없음 |
| comment_1k | comment_1k | 2011 | 0.00% | 18.21 | 19.17 | 23.70 | 25.16 | 30.62 (표본 부족) | 69.00 | 0 | 2026-11-30 11:09:45 | 2026-11-30 11:12:00 | 0 | 오류 없음 |
| comment_10k | comment_10k | 2011 | 0.00% | 28.81 | 27.84 | 32.26 | 34.99 | 43.62 (표본 부족) | 86.12 | 0 | 2026-11-30 11:13:28 | 2026-11-30 11:15:42 | 0 | 오류 없음 |
| delete_10k | delete_10k | 200 | 0.00% | 633.40 | 629.86 | 664.43 | 674.77 (표본 부족) | 686.84 (표본 부족) | 724.05 | 0 | 2026-11-30 11:16:40 | 2026-11-30 11:18:58 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| post_create | post_201 | 2011 |
| race | comment_201 | 3000 |
| race | nick_204 | 1000 |
| race | post_201 | 3000 |
| comment_0 | comment_201 | 2011 |
| comment_1k | comment_201 | 2011 |
| comment_10k | comment_201 | 2011 |
| delete_10k | delete_204 | 200 |

### post_create pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 6033회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.325 | 653.3 | 2011 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.080 | 160.5 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.002 | 4.0 | 0 | `BEGIN` |

### race pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 30004회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 7000 | 0.000 | 2.3 | 0 | `BEGIN` |
| 6000 | 0.271 | 1623.5 | 6000 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 3000 | 0.089 | 265.6 | 3000 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.080 | 239.3 | 3000 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.014 | 40.6 | 5912 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 3000 | 0.008 | 22.8 | 3000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |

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
| 2011 | 0.269 | 540.9 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.079 | 158.0 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.050 | 99.9 | 3547 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.036 | 72.8 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 4.3 | 0 | `BEGIN` |

### comment_1k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 10055회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 1.879 | 3777.9 | 2023132 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.255 | 513.1 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.076 | 153.2 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.038 | 77.2 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.002 | 3.7 | 0 | `BEGIN` |

### comment_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 10055회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 5.635 | 11331.5 | 20122132 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 2011 | 0.082 | 164.6 | 2011 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.021 | 42.7 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1 for shar …` |
| 2011 | 0.009 | 17.5 | 2011 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 2011 | 0.000 | 0.9 | 0 | `BEGIN` |

### delete_10k pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 2003800회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2000000 | 0.016 | 32760.4 | 2000000 | `delete from comments where id=$1` |
| 2000 | 0.015 | 30.2 | 0 | `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified_at,r1_0.modified_by,r1_0.nickname,r1_0.post_id,p2_0.id,p2_0.account_id,p2_0.con …` |
| 400 | 0.012 | 5.0 | 400 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 400 | 0.008 | 3.2 | 0 | `BEGIN READ ONLY` |
| 200 | 7.036 | 1407.1 | 2000000 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 200 | 0.516 | 103.2 | 200 | `delete from posts where id=$1` |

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
