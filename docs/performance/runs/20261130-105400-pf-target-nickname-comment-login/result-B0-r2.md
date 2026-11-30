## 점검 (덧붙임)

- 회차 폴더: `20261130-1153-deep3-B0-r2`
- `sha256.txt` = `~/runs/20261130-deep3-harness/SHA256SUMS`: 같음 (cmp 일치, 실행 전 `sha256sum -c` 전부 OK)
- app 이미지 ID: `containers-start.txt` = `sha256:b3a5479278ce09a99932d5ce5a19d2f6d497c854c988c7404447d849bf274a22`. post_create·race의 containers-before/after에서도 같음. 요청에 적힌 ID와 같음 (B0-r1의 `2f60ba54…`와는 다름. 같은 커밋 1ea3115f를 다시 빌드한 것이라고 요청에 적혀 있음)
- 재시작 0, OOM 없음
- problems.log: 비어 있음 (오류 없음). 측정 구간의 app.log·postgres.log에 ERROR·exception 0줄
- 참고: race의 닉네임 불일치(stale) 행: posts 336/3000, comments 434/3000, 계정 479개 (B0-r1: 325, 497, 518)

# 20261130-1153-deep3-B0-r2

label=B0-r2 scenarios=post_create race dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| post_create | post_create | 2011 | 0.00% | 12.50 | 13.13 | 15.96 | 16.76 | 19.67 (표본 부족) | 78.91 | 0 | 2026-11-30 11:54:18 | 2026-11-30 11:56:33 | 0 | 오류 없음 |
| race | race_post | 3000 | 0.00% | 21.60 | 18.69 | 37.27 | 45.18 | 73.19 (표본 부족) | 194.68 | 0 | 2026-11-30 11:57:29 | 2026-11-30 11:57:33 | 0 | 오류 없음 |
| race | race_comment | 3000 | 0.00% | 23.81 | 20.19 | 40.73 | 48.33 | 96.54 (표본 부족) | 193.39 | 0 | 2026-11-30 11:57:29 | 2026-11-30 11:57:33 | 0 | 오류 없음 |
| race | race_nick | 1000 | 0.00% | 30.06 | 26.25 | 46.89 | 57.62 (표본 부족) | 110.98 (표본 부족) | 192.83 | 0 | 2026-11-30 11:57:29 | 2026-11-30 11:57:33 | 0 | 오류 없음 |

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
| 2011 | 0.368 | 739.1 | 2011 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.048 | 96.2 | 2011 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 2011 | 0.002 | 4.0 | 0 | `BEGIN` |

### race pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 30004회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 7000 | 0.000 | 1.9 | 0 | `BEGIN` |
| 6000 | 0.009 | 51.9 | 6000 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 3000 | 0.431 | 1292.1 | 3000 | `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,post_id) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.412 | 1234.5 | 3000 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 3000 | 0.008 | 23.8 | 5912 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.po …` |
| 3000 | 0.007 | 21.3 | 3000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |

### race 사후 DB 대조 (`race/race-check.txt`)

posts·comments 행: 항목|전체|현재 닉네임과 다름(stale)|옛 닉네임(=username)

```
changed_accounts|1000
posts|3000|336|336
comments|3000|434|434
accounts_with_stale|479
```

## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)

- post_create: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0
- race: accounts,posts,comments,posts_10k,posts_1k=2000,1000,0,0,0

## problems.log

```
오류 없음
```
