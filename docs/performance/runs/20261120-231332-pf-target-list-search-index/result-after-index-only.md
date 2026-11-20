# 20261121-after-b7c5a2e6 — 변경 후 6개 시나리오

- 대상: `http://<pf-target>:18080` (pf-target, compose `postforge-bench`). 떠 있던 이미지 그대로이며 이 회차에서 배포·재시작하지 않았다. 전 항목에서 app 컨테이너 시작 시각(2026-11-21 00:36:39 KST, 첫 항목 시작 약 1분 전)·이미지 ID(`sha256:037c283f…`) 동일, restarts=0, OOM 없음((0)절, `<항목>/containers-before/after.txt`).
- 데이터 준비(항목마다 다시, list_deep은 반복마다): seed.sql → extend.sh 1000 1000000 → Redis flushall → VACUUM ANALYZE posts → CHECKPOINT → 글 수 1,000,000 확인 → 30초 대기. 8번 모두 1,000,000건(`<항목>/prepare.log`, `progress.log`).
- 항목마다: prep.js(로그인 600건, 토큰 파일; 8번 모두 600/600 성공) → 워밍업 20초(같은 부하 방식, 결과 제외) → pg_stat_statements reset → 측정 → pgss 덤프. 한 번에 하나씩 아래 순서로 돌렸다.
  1. list_deep: constant-arrival-rate 5/s × 800초, 3회(`list_deep-r1`~`r3`)
  2. list_first: 15/s × 134초, 1회
  3. search(keyword=측정용): 3/s × 667초, 1회
  4. search_two(keyword=측정): 3/s × 667초, 1회
  5. search_rare(keyword="글 "+100000~999999 무작위): constant-vus 1명 × 300초, 1회
  6. post_create: 15/s × 134초, 1회 (측정 대상은 `POST /api/posts`. 만든 글을 지우는 DELETE는 보조 요청 `api:aux`로 응답 시간 집계에서 빠지지만 pgss에는 섞여 있다. 보조 요청 2011건 모두 2xx)
- 스크립트: `run.sh`·`api.js`·`prep.js`·`extend.sh`·`analyze.py`는 `20261120-before-bea55d7a`의 것을 고치지 않고 복사했다(cmp로 5개 모두 동일 확인. 그래서 run.sh 첫 줄 주석은 "변경 전(bea55d7a)" 그대로다). 회차 이름·testid는 run.sh가 폴더 이름에서 가져온다.
- Prometheus testid: `20261121-after-b7c5a2e6-<항목>` (`list_deep-r1`, `list_deep-r2`, `list_deep-r3`, `list_first`, `search`, `search_two`, `search_rare`, `post_create`).
- 파일: 항목 폴더마다 `screen.txt`·`summary.json`(k6 요약), `points.json.gz`(원본 포인트), `pgss.csv`, `docker-stats-before/after.txt`, `app.log`, `postgres.log`, `warmup.txt`, `prep.txt`, `prepare.log`, `indexes.txt`.
- Mac 스왑 증가 여부는 이 VM에서 볼 수 없어 확인하지 못했다.
- 오류: 전 항목 없음(`problems.log` 빈 파일). 실패 요청 0, 보내지 못한 요청 0, k6 exit 모두 0, 앱 ERROR/WARN 로그 0줄, PostgreSQL ERROR/FATAL 로그 0줄, 컨테이너 재시작 없음.
- 이상 징후(오류는 아님, 모두 200 응답): 4~5.6초짜리 요청이 드물게 섞여 최대값과 평균을 끌어올렸다. 이전 회차(`20261120-before-bea55d7a`)의 arrival-rate 항목에는 1초 넘는 요청이 없었다.

  | 항목 | 요청 수 | 3초 초과 건수 | 최대(ms) | 3초 이하 중 최대(ms) |
  |---|---:|---:|---:|---:|
  | list_deep-r1 / r2 / r3 | 4001 / 4000 / 4000 | 5 / 10 / 10 | 4120 / 4123 / 4116 | 110 / 104 / 122 |
  | list_first | 2010 | 6 | 4064 | 34 |
  | search | 2002 | 6 | 4443 | 599 |
  | search_two | 2002 | 0 | 649 | 649 |
  | search_rare | 104909 | 12 | 5642 | 51 |
  | post_create | 2011 | 0 | 25 | 25 |

  - list_deep·list_first·search의 느린 요청은 k6에서 waiting이 약 4.05~4.1초 더 붙었는데(connecting·blocked 0, 재사용 연결), 앱 로그(`RequestLoggingFilter`)에는 elapsedMs 1초 초과가 한 건도 없다. list_first에서 대조한 건은 앱 쪽 elapsedMs 약 19ms였다. 지연이 앱 필터에 닿기 전 구간에서 생겼다는 것까지만 확인했고 원인은 모른다. 응답 시각은 대부분 매 10초 경계 +0.48초 부근에 몰려 있다.
  - search_rare의 12건은 다르다. 앱 로그에도 elapsedMs 4.6~5.6초로 12건이 그대로 찍혀 있다(앱·DB 안에서 걸린 시간).
- 참고: list_deep은 setup 로그인부터 측정 끝까지 831~833초로 접근 토큰 수명(900초) 안이었다. posts 인덱스는 이전 회차(`idx_posts_account_id`, `idx_posts_created_at`, `posts_pkey`)와 다르다((0)절).


## (0) 측정 시작 시점의 app 컨테이너와 posts 인덱스

`<항목>/containers-before.txt`(데이터 준비 뒤, setup 로그인 직전의 docker inspect). 시작 시각은 UTC 원문과 KST.

| 항목 | app 시작 시각(UTC) | KST | 이미지 ID | restarts | OOM |
|---|---|---|---|---:|---|
| list_deep-r1 | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| list_deep-r2 | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| list_deep-r3 | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| list_first | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| search | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| search_two | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| search_rare | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |
| post_create | 2026-11-20T15:36:39.662889253Z | 2026-11-21 00:36:39 | `sha256:037c283f8ed6f79122ea367a2537fdcb58ceaefdf3ac5ed0c2936d1e61aaae8c` | 0 | false |

posts 인덱스 (`<항목>/indexes.txt`, 데이터 준비 직후 pg_indexes) — 모든 항목 동일:

```
idx_posts_account_id :: CREATE INDEX idx_posts_account_id ON public.posts USING btree (account_id)
idx_posts_content_trgm :: CREATE INDEX idx_posts_content_trgm ON public.posts USING gin (lower((content)::text) gin_trgm_ops)
idx_posts_created_at_id :: CREATE INDEX idx_posts_created_at_id ON public.posts USING btree (created_at DESC, id DESC)
idx_posts_title_trgm :: CREATE INDEX idx_posts_title_trgm ON public.posts USING gin (lower((title)::text) gin_trgm_ops)
posts_pkey :: CREATE UNIQUE INDEX posts_pkey ON public.posts USING btree (id)
```

## (1) 시나리오별 결과

응답 시간은 `api:<시나리오>` 태그 요청만 집계(ms, k6 원본 포인트에서 계산). 워밍업 20초는 포함하지 않는다. list_deep은 반복별 행과 세 반복의 포인트를 합쳐 다시 계산한 합산 행. 요청 수 2,000건 미만이면 p95, 10,000건 미만이면 p99에 '표본 부족'.

| 시나리오(항목) | 요청 수 | 실패율 | 상태 코드별 개수 | 평균 | p50 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---:|---:|---|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| list_deep-r1 | 4001 | 0.00% | 200×4001 | 62.91 | 57.19 | 85.98 | 93.65 (표본 부족) | 4120.28 | 0 | 2026-11-21 00:40:11 | 2026-11-21 00:53:32 | 0 | 오류 없음 |
| list_deep-r2 | 4000 | 0.00% | 200×4000 | 66.44 | 57.69 | 84.80 | 93.94 (표본 부족) | 4123.05 | 0 | 2026-11-21 00:56:03 | 2026-11-21 01:09:24 | 0 | 오류 없음 |
| list_deep-r3 | 4000 | 0.00% | 200×4000 | 66.06 | 57.43 | 82.93 | 87.96 (표본 부족) | 4115.82 | 0 | 2026-11-21 01:11:56 | 2026-11-21 01:25:16 | 0 | 오류 없음 |
| **list_deep 합산(3회)** | 12001 | 0.00% | 200×12001 | 65.13 | 57.44 | 84.54 | 92.22 | 4123.05 | 0 | 2026-11-21 00:40:11 | 2026-11-21 01:25:16 | 0/0/0 | 오류 없음 |
| list_first | 2010 | 0.00% | 200×2010 | 33.75 | 22.09 | 24.89 | 29.16 (표본 부족) | 4064.15 | 0 | 2026-11-21 01:27:48 | 2026-11-21 01:30:02 | 0 | 오류 없음 |
| search | 2002 | 0.00% | 200×2002 | 400.01 | 389.76 | 423.49 | 450.65 (표본 부족) | 4443.26 | 0 | 2026-11-21 01:32:35 | 2026-11-21 01:43:39 | 0 | 오류 없음 |
| search_two | 2002 | 0.00% | 200×2002 | 465.77 | 461.48 | 507.97 | 539.29 (표본 부족) | 649.37 | 0 | 2026-11-21 01:46:11 | 2026-11-21 01:57:17 | 0 | 오류 없음 |
| search_rare | 104909 | 0.00% | 200×104909 | 2.75 | 2.00 | 2.78 | 3.86 | 5641.77 | 0 | 2026-11-21 01:59:47 | 2026-11-21 02:04:47 | 0 | 오류 없음 |
| post_create | 2011 | 0.00% | 201×2011 | 8.17 | 8.68 | 11.13 | 12.61 (표본 부족) | 25.13 | 0 | 2026-11-21 02:07:19 | 2026-11-21 02:09:33 | 0 | 오류 없음 |

## (2) 측정 구간 pg_stat_statements — 호출 수 상위 쿼리

시나리오마다 워밍업 뒤 reset, 측정 직후 덤프. reset·덤프 쿼리 자신도 행으로 들어 있다.

### list_deep-r1 (측정 대상 요청 4001건, pgss 9행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 7825 | 0.100 | 779.3 | 156500 | 55141 | 17404 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 4001 | 33.366 | 133498.4 | 80020 | 7704824 | 16 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |
| 4001 | 16.576 | 66319.1 | 4001 | 60851209 | 0 | 0 | `select count(*) from posts p1_0` |
| 4001 | 0.017 | 69.3 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4001 | 0.004 | 16.0 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4001 | 0.003 | 11.8 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4001 | 0.002 | 9.5 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4001 | 0.002 | 8.3 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r1/pgss.csv`)

### list_deep-r2 (측정 대상 요청 4000건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 7847 | 0.097 | 762.1 | 156940 | 55306 | 17575 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 4000 | 34.430 | 137721.4 | 80000 | 7655047 | 63 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |
| 4000 | 17.177 | 68708.4 | 4000 | 60836000 | 0 | 0 | `select count(*) from posts p1_0` |
| 4000 | 0.017 | 69.3 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4000 | 0.003 | 13.5 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4000 | 0.003 | 10.4 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4000 | 0.002 | 8.7 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4000 | 0.002 | 8.0 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r2/pgss.csv`)

### list_deep-r3 (측정 대상 요청 4000건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 7822 | 0.102 | 800.6 | 156440 | 55140 | 17411 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 4000 | 17.104 | 68414.1 | 4000 | 60836000 | 0 | 0 | `select count(*) from posts p1_0` |
| 4000 | 0.018 | 73.7 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4000 | 0.004 | 15.3 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4000 | 0.003 | 10.6 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4000 | 0.002 | 9.3 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4000 | 0.002 | 8.0 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 3999 | 34.105 | 136386.4 | 79980 | 7643445 | 88 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r3/pgss.csv`)

### list_first (측정 대상 요청 2010건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2010 | 18.662 | 37510.7 | 2010 | 30570090 | 0 | 0 | `select count(*) from posts p1_0` |
| 2010 | 0.047 | 94.5 | 40200 | 14070 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 2010 | 0.005 | 9.4 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2010 | 0.003 | 6.5 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2010 | 0.002 | 4.4 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2010 | 0.002 | 4.3 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2010 | 0.002 | 4.0 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 1793 | 0.020 | 36.7 | 35860 | 7172 | 0 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |

(호출 수 상위 8개만 표시. 전체는 `list_first/pgss.csv`)

### search (측정 대상 요청 2002건, pgss 9행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2002 | 386.767 | 774307.7 | 2002 | 400746044 | 400664207 | 0 | `select count(*) from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\'` |
| 2002 | 0.073 | 146.8 | 40040 | 14014 | 11510 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 2002 | 0.041 | 82.8 | 40040 | 14014 | 13948 | 0 | `select p1_0.id from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\' order by p1_0.created_at desc,p1_0.id desc fetch first $3 rows only` |
| 2002 | 0.009 | 17.2 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2002 | 0.005 | 9.7 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2002 | 0.003 | 5.7 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2002 | 0.003 | 5.5 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2002 | 0.003 | 5.1 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `search/pgss.csv`)

### search_two (측정 대상 요청 2002건, pgss 10행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2002 | 461.707 | 924337.8 | 2002 | 408405998 | 408395205 | 0 | `select count(*) from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\'` |
| 2002 | 0.072 | 144.0 | 40040 | 14014 | 11924 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 2002 | 0.036 | 72.0 | 40040 | 14014 | 14006 | 0 | `select p1_0.id from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\' order by p1_0.created_at desc,p1_0.id desc fetch first $3 rows only` |
| 2002 | 0.008 | 16.4 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2002 | 0.005 | 10.6 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2002 | 0.003 | 5.5 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2002 | 0.003 | 5.2 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2002 | 0.003 | 5.2 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `search_two/pgss.csv`)

### search_rare (측정 대상 요청 104909건, pgss 8행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 202879 | 0.006 | 1183.0 | 202879 | 811516 | 24951 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1)` |
| 104909 | 1.004 | 105301.6 | 104909 | 10131742 | 2568593 | 0 | `select p1_0.id from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\' order by p1_0.created_at desc,p1_0.id desc fetch first $3 rows only` |
| 104909 | 0.002 | 176.2 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 104909 | 0.001 | 146.0 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2)` |
| 104909 | 0.001 | 145.1 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1) group by pl1_0.post_id` |
| 104909 | 0.001 | 142.0 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1) group by c1_0.post_id` |
| 104909 | 0.001 | 130.0 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |
| 1 | 0.192 | 0.2 | 1 | 0 | 0 | 0 | `select 'reset_at', now(), pg_stat_statements_reset()` |

### post_create (측정 대상 요청 2011건, 보조 요청 2011건, pgss 10행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 4022 | 0.027 | 107.2 | 4022 | 16088 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 4022 | 0.001 | 4.9 | 0 | 0 | 0 | 0 | `BEGIN` |
| 2011 | 0.301 | 605.2 | 2011 | 39412 | 33 | 0 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.109 | 220.2 | 2011 | 36456 | 0 | 0 | `delete from posts where id=$1` |
| 2011 | 0.091 | 182.2 | 2011 | 17310 | 0 | 0 | `insert into post_tags (post_id,tag) values ($1,$2)` |
| 2011 | 0.055 | 111.3 | 2011 | 12324 | 0 | 0 | `delete from post_tags where post_id=$1` |
| 2011 | 0.054 | 108.4 | 2011 | 6033 | 0 | 0 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 2011 | 0.025 | 51.0 | 0 | 0 | 0 | 0 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.post_id=$1 order by c1_0.created_at desc` |

(호출 수 상위 8개만 표시. 전체는 `post_create/pgss.csv`)
