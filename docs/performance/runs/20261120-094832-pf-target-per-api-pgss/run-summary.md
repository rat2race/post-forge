# 2026-11-20 API별 측정과 병목 추적

API 26개를 하나씩 따로 부하를 걸어 응답 시간과 DB 사용량을 재고, 느린 세 개를 `EXPLAIN`으로 추적한 기록이다.

## 결론

- DB가 응답 시간을 정하는 API는 글 목록 계열 세 개(`list_deep`, `search`, `list_first`)뿐이다. 나머지 23개는 요청 1건의 DB 실행 시간이 1.1ms 이하다.
- `list_deep`(깊은 페이지)은 `OFFSET`으로 건너뛰는 글 50만 건의 본문까지 읽는다. 요청 1건에 약 836MB를 읽는다.
- `search`는 20건을 가져오는 쿼리가 아니라 전체 개수를 세는 쿼리가 시간을 쓴다. 측정 검색어가 글 100만 건에 모두 걸려 본문 쿼리는 앞 20건에서 끝나지만, 11건만 걸리는 검색어로 바꾸면 본문 쿼리도 100만 건을 훑어 6초가 걸린다.
- `list_first`(앞쪽 페이지)는 22ms 중 19ms가 전체 개수 세기다.
- 로그인과 비밀번호 변경은 DB를 거의 쓰지 않고 앱 CPU를 쓴다(비밀번호 해시).

## 환경

| 항목 | 값 |
|---|---|
| 장비 | Mac mini M4 24GB 위의 Lima VM 두 대 |
| 측정 대상 VM (`pf-target`) | 4 vCPU / 8GiB. 앱·PostgreSQL·Redis를 Docker Compose로 실행 |
| 부하 VM (`pf-control`) | 4 vCPU / 6GiB. k6 v2.3.0 |
| 앱 | 2026-11-09 작업 트리 빌드(커밋 해시 없음). Spring Boot 4.1.1 |
| DB | PostgreSQL 18.4, `shared_buffers` 128MB, `pg_stat_statements` + `track_io_timing` |
| 데이터 | 글 100만 건(본문 600자), `posts` 표 1,563MB, 인덱스 69MB |
| 시각 | 2026-11-20 09:48:32 ~ 11:41:15 KST |

운영 환경이 아니다. 같은 장비에서 구현을 비교하기 위한 값이고 운영 수용량으로 읽지 않는다.

## 측정 방법

- k6 `constant-arrival-rate`. `list_deep` 초당 5건 × 400초, `search` 초당 3건 × 667초, 나머지 초당 15건 × 134초. API마다 약 2,000건, 1회.
- API마다 데이터를 새로 넣고(`VACUUM ANALYZE`, `CHECKPOINT`) 20초 워밍업 뒤 `pg_stat_statements`를 비우고 측정했다. 그래서 DB 수치에는 그 API의 측정 구간만 들어 있다.
- `list_first`는 0~9쪽, `list_deep`은 0~49,999쪽에서 무작위, `search`는 검색어 `측정용`(모든 글의 제목에 있음)의 첫 쪽이다. 셋 다 `size=20`, 정렬은 기본값(`createdAt,DESC`).
- 요청 전후 Mac 스왑: Swapins +4,179쪽(약 65MB), Swapouts +0. 내보내기가 없어 회차는 쓰되 최대값은 쓰지 않는다.

## 응답 시간과 DB 사용량

느린 순서로 위 세 개와, 비교용으로 몇 개만 적는다. 26개 전체는 [result.md](./result.md)에 있다.

| API | 요청 수 | 평균 | p95 | p99 | 1건당 DB 시간 | 1건당 읽은 블록 | 그중 캐시 밖 | 1건당 WAL |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `list_deep` | 2,001 | 256ms | 452ms | 527ms | 250.7ms | 106,985 | 106,382 | 0 |
| `search` | 2,002 | 176ms | 204ms | 241ms | 170.0ms | 200,007 | 183,997 | 0 |
| `list_first` | 2,010 | 22ms | 25ms | 28ms | 19.4ms | 2,782 | 0 | 0 |
| `login` | 2,010 | 55ms | 57ms | 63ms | 0.015ms | 6 | 0 | 0 |
| `detail` | 2,010 | 9ms | 12ms | 14ms | 0.43ms | 4 | 1.6 | 0 |
| `post_create` | 2,011 | 7ms | 9ms | 10ms | 0.61ms | 57 | 0 | 895B |
| `post_update` | 2,011 | 5ms | 8ms | 9ms | 0.83ms | 92 | 0 | 1,360B |

블록 하나는 8KB다. "캐시 밖"은 PostgreSQL 버퍼(128MB)에 없어 운영체제에 읽기를 요청한 블록이다. 아래 모니터링에서 보듯 디스크 읽기는 0이라, 이 읽기는 운영체제 페이지 캐시에서 나왔다.

`post_create`·`post_update`의 DB 수치에는 측정용 글을 만들고 지우는 준비 요청의 쿼리가 섞여 있다.

### 쿼리별 시간 (pg_stat_statements)

| API | 쿼리 | 호출 | 평균 |
|---|---|---:|---:|
| `list_deep` | `select … from posts order by created_at desc offset $1 fetch first $2 rows only` | 2,001 | 219.2ms |
| `list_deep` | `select count(id) from posts` | 2,001 | 31.4ms |
| `search` | `select count(id) from posts where lower(title) like $1 or lower(content) like $2` | 2,002 | 169.9ms |
| `search` | 같은 조건의 본문 조회 | 2,002 | 0.12ms |
| `list_first` | `select count(id) from posts` | 2,010 | 19.3ms |
| `list_first` | 본문 조회 | 2,010 | 0.08ms |

## 모니터링 (Prometheus)

각 API의 측정 구간을 Prometheus에서 조회한 값이다. 서버 응답 시간은 앱의 `http_server_requests_seconds` 히스토그램, CPU는 cAdvisor의 `container_cpu_usage_seconds_total`, 디스크는 `container_fs_reads_bytes_total`이다.

| 구간 | 시각 | 서버 평균 | 서버 p95 | 앱 CPU | PostgreSQL CPU | VM CPU 사용률 | 커넥션 대기 | PostgreSQL 디스크 읽기 |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| `list_first` | 10:01:18~10:03:33 | 21ms | 27ms | 0.04코어 | 0.81코어 | 23% | 0 | 0 |
| `list_deep` | 10:05:07~10:11:47 | 256ms | 459ms | 0.03코어 | 1.46코어 | 39% | 0 | 0 |
| `search` | 10:13:22~10:24:30 | 174ms | 202ms | 0.02코어 | 1.79코어 | 47% | 0 | 0 |
| `login` | 09:49:53~09:52:07 | - | - | 0.82코어 | 0.01코어 | 22% | 0 | 0 |

- 세 API 모두 CPU를 쓰는 쪽은 PostgreSQL이고 앱은 0.05코어 미만이다. 앱 코드가 아니라 쿼리가 병목이다.
- 서버 히스토그램의 평균·p95가 k6 값과 같다. 네트워크나 부하 발생 쪽 지연은 없다.
- 커넥션 대기와 디스크 읽기가 0이다. 커넥션 풀이나 디스크가 아니라 PostgreSQL이 메모리의 페이지를 훑는 CPU 시간이다.
- `login`은 반대로 앱이 0.82코어를 쓴다.

조회식(구간 길이 `d`, 끝 시각 기준):

```promql
histogram_quantile(0.95, sum by (le) (increase(http_server_requests_seconds_bucket{job="bench-app",uri="/api/posts",method="GET"}[d])))
sum(rate(container_cpu_usage_seconds_total{name="postforge-bench-postgres-1"}[d]))
1 - avg(rate(node_cpu_seconds_total{instance="pf-target",mode="idle"}[d]))
max(max_over_time(hikaricp_connections_pending{job="bench-app"}[d]))
```

## EXPLAIN으로 추적

측정이 끝난 뒤(22:47 KST) 같은 DB에서 `EXPLAIN (ANALYZE, BUFFERS)`를 한 번씩 실행했다. 부하가 없고 캐시가 식은 상태의 한 번 실행이라 시간은 위 평균보다 길다. 읽은 블록 수는 위 표와 맞는다. 전체 출력은 [explain-before.txt](./explain-before.txt)에 있다.

### `list_deep`: 건너뛰는 50만 건의 본문을 읽는다

```
Limit (actual time=1006.916..1006.930 rows=20.00 loops=1)
  Buffers: shared hit=104 read=102355
  ->  Index Scan Backward using idx_posts_created_at on posts p1_0 (actual time=0.088..989.246 rows=500020.00 loops=1)
Execution Time: 1037.146 ms
```

인덱스를 뒤에서부터 읽으며 50만 20건을 표에서 꺼낸 뒤 앞의 50만 건을 버린다. `idx_posts_created_at`에는 `created_at`만 있어, 건너뛸 행도 표에서 읽어야 한다. 102,459블록(약 800MB)이다.

### `search`: 개수 세기가 표 전체를 읽는다

```
Finalize Aggregate (actual time=480.621..481.902 rows=1.00 loops=1)
  Buffers: shared hit=12924 read=187077
  ->  Gather (Workers Launched: 2)
        ->  Parallel Seq Scan on posts p1_0 (actual time=4.251..452.312 rows=333333.33 loops=3)
              Filter: ((lower((title)::text) ~~ '%측정용%'::text) OR (lower((content)::text) ~~ '%측정용%'::text))
Execution Time: 482.330 ms
```

`LIKE '%…%'`는 B-tree 인덱스를 쓸 수 없어 표 200,001블록(1.56GB)을 전부 읽는다. 본문 조회는 인덱스 순서로 읽다가 조건에 맞는 20건이 차면 멈추므로 0.09ms다. 다만 이것은 검색어가 모든 글에 걸리기 때문이다.

걸리는 글이 11건인 검색어(`글 99999`)로 같은 두 쿼리를 실행하면 개수 세기 2,002ms, 본문 조회 6,128ms다. 본문 조회가 20건을 채우지 못해 인덱스 끝까지 100만 건을 읽는다(`Rows Removed by Filter: 999989`). 실제 검색은 이쪽에 가깝다. 출력은 [explain-candidates.txt](./explain-candidates.txt)의 `B1`에 있다.

### `list_first`: 개수 세기가 인덱스 전체를 읽는다

```
Finalize Aggregate (actual time=97.085..99.993 rows=1.00 loops=1)
  Buffers: shared hit=15 read=2744
  ->  Parallel Index Only Scan using posts_pkey on posts p1_0 (actual time=0.059..70.484 rows=333333.33 loops=3)
        Heap Fetches: 5
Execution Time: 100.020 ms
```

본문 조회는 0.11ms(29블록)다. 개수 세기는 표 대신 기본 키 인덱스(2,759블록, 22MB)만 읽지만 100만 건을 모두 센다.

## 고칠 후보 확인

후보를 트랜잭션 안에서 만들고 `EXPLAIN`을 실행한 뒤 되돌렸다. 측정 DB에는 남기지 않았다. 출력은 [explain-candidates.txt](./explain-candidates.txt)에 있다.

| 후보 | 대상 | 전 | 후 |
|---|---|---:|---:|
| `(created_at, id)` 인덱스에서 id 20개만 먼저 고르고 본문은 id로 조회 | `list_deep` 본문 (50만 건 건너뜀) | 1,037ms / 102,459블록 | 38ms |
| 같은 방식 | 마지막 쪽 (100만 건 건너뜀) | - | 96ms |
| `pg_trgm` GIN 인덱스(`lower(title)`, `lower(content)`) | 11건 걸리는 검색어의 개수 세기 | 2,002ms | 5.7ms |
| 같은 인덱스 | 11건 걸리는 검색어의 본문 조회 | 6,128ms | 4.8ms |
| 같은 인덱스 | 모든 글에 걸리는 검색어의 개수 세기 | 482ms | 402ms (그대로 전체 읽기) |

- id만 먼저 고르면 인덱스만 읽는다(`Index Only Scan`, `Heap Fetches: 5`). 건너뛰는 행의 본문을 읽지 않는다.
- trigram 인덱스는 걸리는 글이 적을 때만 쓰인다. 모든 글에 걸리는 검색어는 인덱스가 있어도 전체를 읽는 편이 빠르므로 계획이 바뀌지 않는다.
- 조건 없는 개수 세기는 정확한 값을 유지하는 한 줄일 방법이 없다. 프론트가 `totalPages`로 페이지 번호를 그리므로 그대로 둔다.

## 오류와 한계

- k6 비정상 종료, 보내지 못한 요청, 앱 ERROR 로그, PostgreSQL ERROR 로그는 없었다. 위에 적은 API는 실패율 0%다.
- 좋아요 4개와 닉네임 변경 2개는 워밍업이 계정과 닉네임을 먼저 써 버려 실제 경로를 재지 못했다. 이 6개의 값은 쓰지 않는다. 내용은 [result.md](./result.md)의 "읽을 때 알아둘 것"과 [problems.log](./problems.log)에 있다.
- 비밀번호 변경 두 API에 약 2초짜리 응답이 10초 간격으로 섞였다(p99 2.1초). 앱 로그의 처리 시간은 최대 262ms라 앱 밖의 지연이고 원인은 확인하지 못했다.
- `COMMIT`이 `pg_stat_statements`에 거의 잡히지 않아 쓰기 API의 DB 시간과 WAL에는 커밋 몫이 빠져 있다.
- 측정 대상 VM에 11월 13일부터 1초 간격 `docker stats` 스크립트가 돌고 있었다.
- 측정에 쓴 앱은 커밋되지 않은 작업 트리 빌드라 커밋 해시가 없다. 개선 전후 비교는 커밋을 고정해 따로 잰다.
