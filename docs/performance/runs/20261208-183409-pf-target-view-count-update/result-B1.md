# 20261208-1916-view-B1

label=B1 scenarios=hot100 hot400 spread100 spread400 dry=0


## 응답 시간 (ms, k6 summary-export)

n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).

| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| hot100 | hot100 | 10000 | 0.00% | 3.06 | 3.04 | 4.36 | 4.71 | 5.63 | 12.72 | 0 | 2026-12-08 19:20:15 | 2026-12-08 19:21:55 | 0 | 오류 없음 |
| hot400 | hot400 | 10000 | 0.00% | 1.33 | 1.27 | 1.53 | 1.63 | 2.36 | 6.69 | 0 | 2026-12-08 19:25:36 | 2026-12-08 19:26:02 | 0 | 오류 없음 |
| spread100 | spread100 | 10000 | 0.00% | 3.19 | 3.27 | 4.40 | 4.74 | 5.58 | 9.93 | 0 | 2026-12-08 19:29:43 | 2026-12-08 19:31:23 | 0 | 오류 없음 |
| spread400 | spread400 | 10000 | 0.00% | 1.32 | 1.27 | 1.51 | 1.62 | 2.19 | 4.48 | 0 | 2026-12-08 19:35:04 | 2026-12-08 19:35:30 | 0 | 오류 없음 |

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
| 10000 | 0.014 | 137.3 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.005 | 52.8 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.004 | 39.8 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 23.1 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 19.7 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.002 | 15.1 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### hot100 조회수 UPDATE 쿼리 (측정 구간)

- calls 101, rows 101, mean 0.051ms: `update posts p1_0 set views=$1 where p1_0.id=$2 and p1_0.views<$3`

### hot100 측정 직후 DB 조회수·Redis 키 (`hot100/after-counts.txt`)

```
after_measure 2026-12-08 19:21:56
db_views_post1|3066
db_views_2_900|0
db_views_901_1000|2001
redis_dbsize 33377
```

### hot400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 60202회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.004 | 35.5 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.001 | 12.8 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.001 | 12.1 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.001 | 10.1 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 8.4 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.001 | 6.8 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### hot400 조회수 UPDATE 쿼리 (측정 구간)

- calls 101, rows 101, mean 0.037ms: `update posts p1_0 set views=$1 where p1_0.id=$2 and p1_0.views<$3`

### hot400 측정 직후 DB 조회수·Redis 키 (`hot400/after-counts.txt`)

```
after_measure 2026-12-08 19:26:02
db_views_post1|3620
db_views_2_900|0
db_views_901_1000|2000
redis_dbsize 38148
```

### spread100 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 61998회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.017 | 169.1 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.006 | 58.7 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.004 | 42.7 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.002 | 24.5 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.002 | 21.0 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.002 | 15.7 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### spread100 조회수 UPDATE 쿼리 (측정 구간)

- calls 999, rows 999, mean 0.027ms: `update posts p1_0 set views=$1 where p1_0.id=$2 and p1_0.views<$3`

### spread100 측정 직후 DB 조회수·Redis 키 (`spread100/after-counts.txt`)

```
after_measure 2026-12-08 19:31:24
db_views_post1|0
db_views_2_900|6281
db_views_901_1000|2000
redis_dbsize 33303
```

### spread400 pg_stat_statements (측정 구간, 호출 수 상위 6)

전체 호출 60000회

| calls | mean(ms) | total(ms) | rows | 쿼리 |
|---:|---:|---:|---:|---|
| 10000 | 0.004 | 42.3 | 10000 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 10000 | 0.001 | 12.4 | 0 | `BEGIN READ ONLY` |
| 10000 | 0.001 | 12.0 | 10000 | `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` |
| 10000 | 0.001 | 10.2 | 10000 | `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` |
| 10000 | 0.001 | 8.3 | 0 | `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` |
| 10000 | 0.001 | 6.8 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |

### spread400 조회수 UPDATE 쿼리 (측정 구간)

- 없음

### spread400 측정 직후 DB 조회수·Redis 키 (`spread400/after-counts.txt`)

```
after_measure 2026-12-08 19:35:30
db_views_post1|0
db_views_2_900|0
db_views_901_1000|0
redis_dbsize 38250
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
