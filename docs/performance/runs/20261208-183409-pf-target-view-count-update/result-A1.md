# 20261208-1843-view-A1

label=A1 scenarios=hot100 hot400 spread100 spread400 dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| hot100 | hot100 | 10000 | 0.00% | 3.31 | 2.42 | 4.51 | 5.81 | 21.24 | 154.90 | 0 | 2026-12-08 18:47:04 | 2026-12-08 18:48:45 | 0 | 오류 없음 |
| hot400 | hot400 | 10000 | 0.00% | 1.11 | 1.01 | 1.26 | 1.43 | 3.27 | 34.47 | 0 | 2026-12-08 18:52:26 | 2026-12-08 18:52:51 | 0 | 오류 없음 |
| spread100 | spread100 | 10000 | 0.00% | 3.14 | 2.98 | 4.77 | 5.23 | 6.19 | 22.40 | 0 | 2026-12-08 18:56:28 | 2026-12-08 18:58:08 | 0 | 오류 없음 |
| spread400 | spread400 | 10000 | 0.00% | 1.02 | 0.97 | 1.20 | 1.30 | 1.82 | 9.05 | 0 | 2026-12-08 19:01:46 | 2026-12-08 19:02:12 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| hot100 | view_200 | 10000 |
| hot400 | view_200 | 10000 |
| spread100 | view_200 | 10000 |
| spread400 | view_200 | 10000 |

### hot100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80004회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.385 | 3852.9 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.010 | 95.5 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.005 | 45.7 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.004 | 40.1 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 19.3 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 17.5 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### hot100 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.385ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### hot100 측정 직후 DB 조회수·Redis 키 (`hot100/after-counts.txt`)

```
after_measure 2026-12-08 18:48:45
db_views_post1|10000
db_views_2_900|0
db_views_901_1000|2001
redis_dbsize 32338
```

### hot400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.039 | 386.0 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.005 | 46.9 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.002 | 16.9 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.002 | 16.2 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.001 | 12.5 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 10.3 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### hot400 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.039ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### hot400 측정 직후 DB 조회수·Redis 키 (`hot400/after-counts.txt`)

```
after_measure 2026-12-08 18:52:52
db_views_post1|10000
db_views_2_900|0
db_views_901_1000|2001
redis_dbsize 37080
```

### spread100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.047 | 468.8 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.017 | 170.5 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.006 | 60.4 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.005 | 51.1 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.003 | 26.6 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 23.2 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### spread100 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.047ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### spread100 측정 직후 DB 조회수·Redis 키 (`spread100/after-counts.txt`)

```
after_measure 2026-12-08 18:58:09
db_views_post1|0
db_views_2_900|10000
db_views_901_1000|2001
redis_dbsize 32261
```

### spread400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 80002회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.013 | 133.0 | 10000 | `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1` |
| 10000 | 0.005 | 54.7 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.002 | 15.7 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.002 | 15.5 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.001 | 12.0 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 9.8 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |

### spread400 조회수 UPDATE 쿼리 (측정 구간)

- calls 10000, rows 10000, mean 0.013ms: `update posts p1_0 set views=(p1_0.views+1) where p1_0.id=$1`

### spread400 측정 직후 DB 조회수·Redis 키 (`spread400/after-counts.txt`)

```
after_measure 2026-12-08 19:02:12
db_views_post1|0
db_views_2_900|10000
db_views_901_1000|2000
redis_dbsize 36977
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
