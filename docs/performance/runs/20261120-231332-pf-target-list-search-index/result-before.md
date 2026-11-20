# 20261120-before-bea55d7a — 변경 전 6개 시나리오

- 대상: `http://<pf-target>:18080` (pf-target, compose `postforge-bench`). 떠 있던 이미지 그대로이며 이 회차에서 배포·재시작하지 않았다. 전 항목에서 app 컨테이너 시작 시각·이미지 ID 동일, restarts=0, OOM 없음((0)절, `<항목>/containers-before/after.txt`).
- 데이터 준비(항목마다 다시, list_deep은 반복마다): seed.sql → extend.sh 1000 1000000 → Redis flushall → VACUUM ANALYZE posts → CHECKPOINT → 글 수 1,000,000 확인 → 30초 대기. 8번 모두 1,000,000건(`<항목>/prepare.log`, `progress.log`).
- 항목마다: prep.js(로그인 600건, 토큰 파일; 8번 모두 600/600 성공) → 워밍업 20초(같은 부하 방식, 결과 제외) → pg_stat_statements reset → 측정 → pgss 덤프. 한 번에 하나씩 아래 순서로 돌렸다.
  1. list_deep: constant-arrival-rate 5/s × 800초, 3회(`list_deep-r1`~`r3`)
  2. list_first: 15/s × 134초, 1회
  3. search(keyword=측정용): 3/s × 667초, 1회
  4. search_two(keyword=측정): 3/s × 667초, 1회
  5. search_rare(keyword="글 "+100000~999999 무작위): constant-vus 1명 × 300초, 1회
  6. post_create: 15/s × 134초, 1회 (측정 대상은 `POST /api/posts`. 만든 글을 지우는 DELETE는 보조 요청 `api:aux`로 응답 시간 집계에서 빠지지만 pgss에는 섞여 있다. 보조 요청 2011건 모두 2xx)
  - arrival-rate 시나리오는 preAllocatedVUs 20, maxVUs 100, 요청 타임아웃 10초. 요청 함수는 `20261120-search-before/api.js` 그대로(파일 동일).
- 스크립트: `api.js`·`prep.js`·`extend.sh`는 `20261120-search-before`의 것을 그대로 복사. `run.sh`는 데이터 준비를 항목마다 하도록 루프 안으로 옮기고 항목 목록·실행 시간·testid·posts 인덱스 조회만 바꿨다. `analyze.py`는 list_deep 합산 행, 표본 부족 기준(p95 2,000건·p99 10,000건), 보조 요청 실패 집계, (0)절을 더했다.
- 회차 폴더에는 시작 전에 이미 파일 6개(`analyze.py`, `api.js`, `extend.sh`, `prep.js`, `run.sh`, `unexplained.txt`; 결과물은 없었음)가 있었다. 지우지 않고 `preexisting/`으로 옮겼고 이 회차에는 쓰지 않았다.
- Prometheus testid: `20261120-before-bea55d7a-<항목>` (`list_deep-r1`, `list_deep-r2`, `list_deep-r3`, `list_first`, `search`, `search_two`, `search_rare`, `post_create`).
- 파일: 항목 폴더마다 `screen.txt`·`summary.json`(k6 요약), `points.json.gz`(원본 포인트), `pgss.csv`, `docker-stats-before/after.txt`, `app.log`, `postgres.log`, `warmup.txt`, `prep.txt`, `prepare.log`, `indexes.txt`.
- Mac 스왑 증가 여부는 이 VM에서 볼 수 없어 확인하지 못했다.
- 오류: 전 항목 없음(`problems.log` 빈 파일). 실패 요청 0, 보내지 못한 요청 0, k6 exit 모두 0, 앱 ERROR/WARN 로그 0줄, PostgreSQL ERROR/FATAL 로그 0줄, 컨테이너 재시작 없음.
- 참고: list_deep은 setup 로그인부터 측정 끝까지 831~832초로 접근 토큰 수명(900초) 안이었다. search_rare는 64건 모두 글 1건을 돌려줬다(결과가 한 페이지 미만이라 count 쿼리 없음).


## (0) 측정 시작 시점의 app 컨테이너와 posts 인덱스

`<항목>/containers-before.txt`(데이터 준비 뒤, setup 로그인 직전의 docker inspect). 시작 시각은 UTC 원문과 KST.

| 항목 | app 시작 시각(UTC) | KST | 이미지 ID | restarts | OOM |
|---|---|---|---|---:|---|
| list_deep-r1 | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| list_deep-r2 | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| list_deep-r3 | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| list_first | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| search | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| search_two | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| search_rare | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |
| post_create | 2026-11-20T13:49:51.060942026Z | 2026-11-20 22:49:51 | `sha256:d48d042bd2675a9098389f580d296b4fcba286a11cbe1a0a09ced61e0adef334` | 0 | false |

posts 인덱스 (`<항목>/indexes.txt`, 데이터 준비 직후 pg_indexes) — 모든 항목 동일:

```
idx_posts_account_id :: CREATE INDEX idx_posts_account_id ON public.posts USING btree (account_id)
idx_posts_created_at :: CREATE INDEX idx_posts_created_at ON public.posts USING btree (created_at)
posts_pkey :: CREATE UNIQUE INDEX posts_pkey ON public.posts USING btree (id)
```

## (1) 시나리오별 결과

응답 시간은 `api:<시나리오>` 태그 요청만 집계(ms, k6 원본 포인트에서 계산). 워밍업 20초는 포함하지 않는다. list_deep은 반복별 행과 세 반복의 포인트를 합쳐 다시 계산한 합산 행. 요청 수 2,000건 미만이면 p95, 10,000건 미만이면 p99에 '표본 부족'.

| 시나리오(항목) | 요청 수 | 실패율 | 상태 코드별 개수 | 평균 | p50 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |
|---|---:|---:|---|---:|---:|---:|---:|---:|---:|---|---|---:|---|
| list_deep-r1 | 4001 | 0.00% | 200×4001 | 258.34 | 254.50 | 458.19 | 529.30 (표본 부족) | 814.36 | 0 | 2026-11-20 23:13:32 | 2026-11-20 23:26:53 | 0 | 오류 없음 |
| list_deep-r2 | 4000 | 0.00% | 200×4000 | 247.39 | 241.72 | 442.58 | 516.89 (표본 부족) | 689.24 | 0 | 2026-11-20 23:28:23 | 2026-11-20 23:41:43 | 0 | 오류 없음 |
| list_deep-r3 | 4001 | 0.00% | 200×4001 | 236.90 | 230.37 | 420.66 | 468.37 (표본 부족) | 586.03 | 0 | 2026-11-20 23:43:11 | 2026-11-20 23:56:31 | 0 | 오류 없음 |
| **list_deep 합산(3회)** | 12002 | 0.00% | 200×12002 | 247.54 | 241.78 | 441.59 | 509.60 | 814.36 | 0 | 2026-11-20 23:13:32 | 2026-11-20 23:56:31 | 0/0/0 | 오류 없음 |
| list_first | 2010 | 0.00% | 200×2010 | 22.63 | 22.86 | 26.71 | 30.03 (표본 부족) | 101.62 | 0 | 2026-11-20 23:57:58 | 2026-11-21 00:00:13 | 0 | 오류 없음 |
| search | 2002 | 0.00% | 200×2002 | 167.42 | 165.75 | 191.85 | 208.01 (표본 부족) | 250.03 | 0 | 2026-11-21 00:01:40 | 2026-11-21 00:12:47 | 0 | 오류 없음 |
| search_two | 2002 | 0.00% | 200×2002 | 167.85 | 166.73 | 187.75 | 206.99 (표본 부족) | 298.28 | 0 | 2026-11-21 00:14:16 | 2026-11-21 00:25:24 | 0 | 오류 없음 |
| search_rare | 64 | 0.00% | 200×64 | 4717.06 | 4644.56 | 5080.80 (표본 부족) | 5271.99 (표본 부족) | 5503.71 | 0 | 2026-11-21 00:26:55 | 2026-11-21 00:31:58 | 0 | 오류 없음 |
| post_create | 2011 | 0.00% | 201×2011 | 8.12 | 8.54 | 10.86 | 13.12 (표본 부족) | 25.62 | 0 | 2026-11-21 00:33:26 | 2026-11-21 00:35:40 | 0 | 오류 없음 |

## (2) 측정 구간 pg_stat_statements — 호출 수 상위 쿼리

시나리오마다 워밍업 뒤 reset, 측정 직후 덤프. reset·덤프 쿼리 자신도 행으로 들어 있다.

### list_deep-r1 (측정 대상 요청 4001건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 4001 | 220.015 | 880281.6 | 80020 | 415008370 | 413985945 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where 1=1 order by p1_0.created_at desc offset $1 rows fetch first $2 rows only` |
| 4001 | 32.370 | 129513.2 | 4001 | 11015736 | 9535091 | 0 | `select count(p1_0.id) from posts p1_0 where 1=1` |
| 4001 | 0.007 | 27.2 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4001 | 0.005 | 20.0 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4001 | 0.003 | 14.0 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4001 | 0.002 | 9.7 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4001 | 0.002 | 8.5 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 3861 | 0.055 | 213.7 | 77220 | 27206 | 13030 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r1/pgss.csv`)

### list_deep-r2 (측정 대상 요청 4000건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 4000 | 210.240 | 840961.5 | 80000 | 412726700 | 411748467 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where 1=1 order by p1_0.created_at desc offset $1 rows fetch first $2 rows only` |
| 4000 | 31.942 | 127770.0 | 4000 | 11013318 | 9509407 | 0 | `select count(p1_0.id) from posts p1_0 where 1=1` |
| 4000 | 0.007 | 27.3 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4000 | 0.005 | 20.1 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4000 | 0.003 | 13.0 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4000 | 0.002 | 9.0 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4000 | 0.002 | 8.6 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 3837 | 0.054 | 208.8 | 76740 | 27039 | 12211 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r2/pgss.csv`)

### list_deep-r3 (측정 대상 요청 4001건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 4001 | 200.403 | 801810.4 | 80020 | 405717258 | 404625659 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where 1=1 order by p1_0.created_at desc offset $1 rows fetch first $2 rows only` |
| 4001 | 31.602 | 126439.6 | 4001 | 11016273 | 9528663 | 0 | `select count(p1_0.id) from posts p1_0 where 1=1` |
| 4001 | 0.006 | 25.5 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4001 | 0.005 | 18.8 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4001 | 0.003 | 12.2 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4001 | 0.002 | 8.7 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4001 | 0.002 | 7.9 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 3846 | 0.052 | 199.8 | 76920 | 27115 | 11599 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r3/pgss.csv`)

### list_first (측정 대상 요청 2010건, pgss 8행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2010 | 19.851 | 39899.8 | 2010 | 5537249 | 0 | 0 | `select count(p1_0.id) from posts p1_0 where 1=1` |
| 2010 | 0.075 | 151.5 | 40200 | 52578 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where 1=1 order by p1_0.created_at desc offset $1 rows fetch first $2 rows only` |
| 2010 | 0.004 | 8.3 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2010 | 0.003 | 6.5 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2010 | 0.002 | 3.7 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2010 | 0.002 | 3.6 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2010 | 0.002 | 3.5 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 1 | 0.147 | 0.1 | 1 | 0 | 0 | 0 | `select 'reset_at', now(), pg_stat_statements_reset()` |

### search (측정 대상 요청 2002건, pgss 10행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2002 | 160.218 | 320755.8 | 2002 | 400400000 | 368362431 | 0 | `select count(p1_0.id) from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\'` |
| 2002 | 0.136 | 271.6 | 40040 | 14014 | 87 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape ' …` |
| 2002 | 0.020 | 39.8 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2002 | 0.006 | 12.7 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2002 | 0.002 | 4.4 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2002 | 0.002 | 4.3 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 2002 | 0.002 | 4.1 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 9 | 0.005 | 0.0 | 0 | 0 | 0 | 0 | `SET application_name = $1` |

(호출 수 상위 8개만 표시. 전체는 `search/pgss.csv`)

### search_two (측정 대상 요청 2002건, pgss 9행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2002 | 160.866 | 322054.6 | 2002 | 400400000 | 368361806 | 0 | `select count(p1_0.id) from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\'` |
| 2002 | 0.137 | 273.8 | 40040 | 14014 | 90 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape ' …` |
| 2002 | 0.020 | 39.6 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2002 | 0.006 | 12.6 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2002 | 0.002 | 4.4 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2002 | 0.002 | 4.2 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 2002 | 0.002 | 4.2 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 1 | 0.134 | 0.1 | 1 | 0 | 0 | 0 | `select 'reset_at', now(), pg_stat_statements_reset()` |

(호출 수 상위 8개만 표시. 전체는 `search_two/pgss.csv`)

### search_rare (측정 대상 요청 64건, pgss 9행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 64 | 4709.288 | 301394.5 | 64 | 13113856 | 13113856 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape ' …` |
| 64 | 0.061 | 3.9 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 64 | 0.036 | 2.3 | 64 | 256 | 247 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1)` |
| 64 | 0.009 | 0.6 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2)` |
| 64 | 0.005 | 0.3 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1) group by pl1_0.post_id` |
| 64 | 0.005 | 0.3 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |
| 64 | 0.002 | 0.2 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1) group by c1_0.post_id` |
| 1 | 0.145 | 0.1 | 1 | 0 | 0 | 0 | `select 'reset_at', now(), pg_stat_statements_reset()` |

(호출 수 상위 8개만 표시. 전체는 `search_rare/pgss.csv`)

### post_create (측정 대상 요청 2011건, 보조 요청 2011건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 4022 | 0.027 | 106.6 | 4022 | 16088 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 4022 | 0.001 | 5.1 | 0 | 0 | 0 | 0 | `BEGIN` |
| 2011 | 0.194 | 390.0 | 2011 | 26458 | 35 | 0 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2011 | 0.109 | 218.4 | 2011 | 34990 | 0 | 0 | `delete from posts where id=$1` |
| 2011 | 0.099 | 198.6 | 2011 | 17236 | 0 | 0 | `insert into post_tags (post_id,tag) values ($1,$2)` |
| 2011 | 0.053 | 107.0 | 2011 | 6033 | 0 | 0 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 2011 | 0.050 | 101.0 | 2011 | 10851 | 0 | 0 | `delete from post_tags where post_id=$1` |
| 2011 | 0.026 | 51.4 | 0 | 0 | 0 | 0 | `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modified_by,c1_0.nickname,c1_0.parent_id from comments c1_0 where c1_0.post_id=$1 order by c1_0.created_at desc` |

(호출 수 상위 8개만 표시. 전체는 `post_create/pgss.csv`)
