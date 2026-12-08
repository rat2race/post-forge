# 20261208-2051-view-A2

label=A2 scenarios=hot100 hot400 spread100 spread400 dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| hot100 | hot100 | 10000 | 0.00% | 2.85 | 2.65 | 4.57 | 4.99 | 5.92 | 11.82 | 0 | 2026-12-08 20:55:31 | 2026-12-08 20:57:11 | 0 | 오류 없음 |
| hot400 | hot400 | 10000 | 0.00% | 1.08 | 1.01 | 1.24 | 1.36 | 2.69 | 8.76 | 0 | 2026-12-08 21:00:52 | 2026-12-08 21:01:18 | 0 | 오류 없음 |
| spread100 | spread100 | 10000 | 0.00% | 2.93 | 2.69 | 4.53 | 4.94 | 5.85 | 16.88 | 0 | 2026-12-08 21:04:59 | 2026-12-08 21:06:39 | 0 | 오류 없음 |
| spread400 | spread400 | 10000 | 0.00% | 1.11 | 1.05 | 1.28 | 1.41 | 2.37 | 12.20 | 0 | 2026-12-08 21:10:20 | 2026-12-08 21:10:46 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| hot100 | view_200 | 10000 |
| hot400 | view_200 | 10000 |
| spread100 | view_200 | 10000 |
| spread400 | view_200 | 10000 |

### hot100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.036 | 355.2 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.012 | 115.9 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.005 | 48.5 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.004 | 44.2 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 24.3 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 22.5 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### hot100 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.036ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### hot100 측정 직후 DB 조회수·Redis 키 (`hot100/after-counts.txt`)

```
after_measure 2026-12-08 20:57:12
db_views_post1|10000
db_views_2_900|0
db_views_901_1000|2001
redis_dbsize 32364
```

### hot400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.013 | 131.7 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.004 | 43.9 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.002 | 16.1 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 15.5 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.001 | 12.0 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 10.1 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### hot400 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.013ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### hot400 측정 직후 DB 조회수·Redis 키 (`hot400/after-counts.txt`)

```
after_measure 2026-12-08 21:01:18
db_views_post1|10000
db_views_2_900|0
db_views_901_1000|2001
redis_dbsize 36926
```

### spread100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.043 | 426.7 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.015 | 153.9 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.005 | 53.0 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.005 | 47.2 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.003 | 25.8 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 23.2 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### spread100 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.043ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### spread100 측정 직후 DB 조회수·Redis 키 (`spread100/after-counts.txt`)

```
after_measure 2026-12-08 21:06:39
db_views_post1|0
db_views_2_900|10000
db_views_901_1000|2000
redis_dbsize 32257
```

### spread400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.013 | 130.7 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.005 | 53.9 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.002 | 16.0 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 15.6 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.001 | 12.2 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 10.1 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### spread400 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.013ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### spread400 측정 직후 DB 조회수·Redis 키 (`spread400/after-counts.txt`)

```
after_measure 2026-12-08 21:10:46
db_views_post1|0
db_views_2_900|10000
db_views_901_1000|2001
redis_dbsize 37042
```

## 데이터 준비 건수 (accounts,posts,views 합)

- hot100: accounts,posts,views_sum=10000,1000,0
- hot400: accounts,posts,views_sum=10000,1000,0
- spread100: accounts,posts,views_sum=10000,1000,0
- spread400: accounts,posts,views_sum=10000,1000,0

## problems.log

```
오류 없음
```
