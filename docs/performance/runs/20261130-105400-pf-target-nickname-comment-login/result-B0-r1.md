## 회차 점검 (덧붙임)

- 회차 폴더: `20261130-1054-deep3-B0-r1`
- `sha256.txt` vs `~/runs/20261130-deep3-harness/SHA256SUMS`: 같음 (7개 파일 모두 일치)
- app 이미지 ID: `containers-start.txt` = `sha256:2f60ba54c14f096caeb569561afb9ccae1919263eca0c218ded996887892cad1`, post_create·race의 before/after 모두 같음 (restarts=0, oom=false). 요청된 이미지와 같음
- problems.log: 비어 있음 (오류 없음)

# 20261130-1054-deep3-B0-r1

label=B0-r1 scenarios=post_create race dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| post_create | post_create | 2011 | 0.00% | 12.71 | 13.29 | 16.14 | 17.13 | 21.58 (표본 부족) | 73.46 | 0 | 2026-11-30 10:55:59 | 2026-11-30 10:58:13 | 0 | 오류 없음 |
| race | race_post | 3000 | 0.00% | 24.63 | 21.33 | 43.33 | 52.52 | 77.04 (표본 부족) | 232.45 | 0 | 2026-11-30 10:59:09 | 2026-11-30 10:59:14 | 0 | 오류 없음 |
| race | race_comment | 3000 | 0.00% | 27.41 | 23.56 | 46.68 | 56.24 | 96.79 (표본 부족) | 241.35 | 0 | 2026-11-30 10:59:09 | 2026-11-30 10:59:14 | 0 | 오류 없음 |
| race | race_nick | 1000 | 0.00% | 31.31 | 27.52 | 50.24 | 58.97 (표본 부족) | 88.17 (표본 부족) | 241.93 | 0 | 2026-11-30 10:59:09 | 2026-11-30 10:59:14 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| post_create | post_201 | 2011 |
| race | comment_201 | 3000 |
| race | nick_204 | 1000 |
| race | post_201 | 3000 |

### post_create pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 6033회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 2011 | 0.356 | 715.8 | 2011 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.047 | 95.3 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 2011 | 0.002 | 3.9 | 0 | `BEGIN` |

### race pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 30004회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 7000 | 0.000 | 2.2 | 0 | `BEGIN` |
| 6000 | 0.008 | 48.1 | 6000 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 3000 | 0.505 | 1514.7 | 3000 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.408 | 1222.7 | 3000 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.008 | 23.6 | 5842 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 3000 | 0.008 | 22.9 | 3000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |

### race 사후 DB 대조 (`race/race-check.txt`)

posts·comments 행: 항목|전체|현재 닉네임과 다름(stale)|옛 닉네임(=username)

```
changed_accounts|1000
posts|3000|325|325
comments|3000|497|497
accounts_with_stale|518
```

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- post_create: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- race: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0

## problems.log

```
오류 없음
```
