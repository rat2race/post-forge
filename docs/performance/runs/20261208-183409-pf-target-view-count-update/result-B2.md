# 20261208-1947-view-B2

label=B2 scenarios=hot100 hot400 spread100 spread400 dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| hot100 | hot100 | 10000 | 0.00% | 3.09 | 3.07 | 4.44 | 4.84 | 5.79 | 14.66 | 0 | 2026-12-08 19:51:33 | 2026-12-08 19:53:14 | 0 | 오류 없음 |
| hot400 | hot400 | 10000 | 0.00% | 1.33 | 1.27 | 1.53 | 1.64 | 2.42 | 5.81 | 0 | 2026-12-08 19:56:55 | 2026-12-08 19:57:20 | 0 | 오류 없음 |
| spread100 | spread100 | 10000 | 0.00% | 3.20 | 3.30 | 4.47 | 4.81 | 5.72 | 26.93 | 0 | 2026-12-08 20:01:02 | 2026-12-08 20:02:42 | 0 | 오류 없음 |
| spread400 | spread400 | 10000 | 0.00% | 1.34 | 1.27 | 1.52 | 1.64 | 2.93 | 7.20 | 0 | 2026-12-08 20:06:23 | 2026-12-08 20:06:49 | 0 | 오류 없음 |

## 역할별 상태 코드 (st_<역할>_<코드> 카운터)

| 시나리오 | 역할_코드 | 개수 |
|---|---|---:|
| hot100 | view_200 | 10000 |
| hot400 | view_200 | 10000 |
| spread100 | view_200 | 10000 |
| spread400 | view_200 | 10000 |

### hot100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 60202회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.014 | 137.9 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.006 | 55.1 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.004 | 39.7 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 23.2 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 20.1 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.002 | 15.1 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### hot100 조회수 UPDATE 쿼리 (측정 구간)

- calls 101, rows 101, mean 0.054ms: `update posts p1_0 set views=$1 where p1_0.id=$2 and p1_0.views<$3`

### hot100 측정 직후 DB 조회수·Redis 키 (`hot100/after-counts.txt`)

```
after_measure 2026-12-08 19:53:14
db_views_post1|6344
db_views_2_900|0
db_views_901_1000|2000
redis_dbsize 33333
```

### hot400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 60000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.004 | 35.4 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.001 | 13.2 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.001 | 12.1 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.001 | 10.0 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 8.3 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.001 | 6.8 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### hot400 조회수 UPDATE 쿼리 (측정 구간)

- 없음

### hot400 측정 직후 DB 조회수·Redis 키 (`hot400/after-counts.txt`)

```
after_measure 2026-12-08 19:57:21
db_views_post1|0
db_views_2_900|0
db_views_901_1000|0
redis_dbsize 38002
```

### spread100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 61998회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.017 | 169.8 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.006 | 62.9 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.004 | 44.3 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 24.6 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 21.3 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.002 | 15.4 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### spread100 조회수 UPDATE 쿼리 (측정 구간)

- calls 999, rows 999, mean 0.028ms: `update posts p1_0 set views=$1 where p1_0.id=$2 and p1_0.views<$3`

### spread100 측정 직후 DB 조회수·Redis 키 (`spread100/after-counts.txt`)

```
after_measure 2026-12-08 20:02:43
db_views_post1|0
db_views_2_900|9498
db_views_901_1000|2001
redis_dbsize 33295
```

### spread400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 60000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.004 | 44.2 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.001 | 13.3 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.001 | 12.1 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.001 | 10.1 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 8.5 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.001 | 7.0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### spread400 조회수 UPDATE 쿼리 (측정 구간)

- 없음

### spread400 측정 직후 DB 조회수·Redis 키 (`spread400/after-counts.txt`)

```
after_measure 2026-12-08 20:06:49
db_views_post1|0
db_views_2_900|0
db_views_901_1000|0
redis_dbsize 38166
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
