# 20261121-after-d8c7b3fe — 6개 시나리오

- 대상: `http://<pf-target>:18080` (pf-target, compose `postforge-bench`). 떠 있던 이미지 그대로이며 이 회차에서 배포·재시작하지 않았다. 전 항목에서 app 컨테이너 시작 시각(2026-11-21 02:13:10 KST, 회차 시작 40초 전)·이미지 ID 동일, restarts=0, OOM 없음((0)절, `<항목>/containers-before/after.txt`).
- 스크립트: `run.sh`·`api.js`·`prep.js`·`extend.sh`·`analyze.py`는 `20261120-before-bea55d7a`의 것을 고치지 않고 복사했다(cmp로 5개 모두 동일 확인. 그래서 `run.sh` 첫 줄 주석은 "변경 전(bea55d7a)" 그대로다). 추가한 파일은 1초 초과 집계용 `slow.py`(→ `slow.md`, (3)절) 하나다.
- 데이터 준비(항목마다 다시, list_deep은 반복마다): seed.sql → extend.sh 1000 1000000 → Redis flushall → VACUUM ANALYZE posts → CHECKPOINT → 글 수 1,000,000 확인 → 30초 대기. 8번 모두 1,000,000건(`<항목>/prepare.log`, `progress.log`).
- 항목마다: prep.js(로그인 600건, 토큰 파일; 8번 모두 600/600 성공) → 워밍업 20초(같은 부하 방식, 결과 제외) → pg_stat_statements reset → 측정 → pgss 덤프. 한 번에 하나씩 아래 순서로 돌렸다.
  1. list_deep: constant-arrival-rate 5/s × 800초, 3회(`list_deep-r1`~`r3`)
  2. list_first: 15/s × 134초, 1회
  3. search(keyword=측정용): 3/s × 667초, 1회
  4. search_two(keyword=측정): 3/s × 667초, 1회
  5. search_rare(keyword="글 "+100000~999999 무작위): constant-vus 1명 × 300초, 1회
  6. post_create: 15/s × 134초, 1회 (측정 대상은 `POST /api/posts`. 만든 글을 지우는 DELETE는 보조 요청 `api:aux`로 응답 시간 집계에서 빠지지만 pgss에는 섞여 있다. 보조 요청 2010건 모두 2xx)
  - arrival-rate 시나리오는 preAllocatedVUs 20, maxVUs 100, 요청 타임아웃 10초.
- Prometheus testid: `20261121-after-d8c7b3fe-<항목>` (`list_deep-r1`, `list_deep-r2`, `list_deep-r3`, `list_first`, `search`, `search_two`, `search_rare`, `post_create`).
- 파일: 항목 폴더마다 `screen.txt`·`summary.json`(k6 요약), `points.json.gz`(원본 포인트), `pgss.csv`, `docker-stats-before/after.txt`, `app.log`, `postgres.log`, `warmup.txt`, `prep.txt`, `prepare.log`, `indexes.txt`.
- Mac 스왑 증가 여부는 이 VM에서 볼 수 없어 확인하지 못했다.
- 오류: 전 항목 없음(`problems.log` 빈 파일). 실패 요청 0, 보내지 못한 요청 0, k6 exit 모두 0, 앱 ERROR/WARN 로그 0줄, PostgreSQL ERROR/FATAL 로그 0줄, 컨테이너 재시작 없음.
- 참고:
  - list_deep은 setup 로그인부터 측정 끝까지 832~833초로 접근 토큰 수명(900초) 안이었다.
  - search_rare는 VU 1명이 응답을 받는 대로 다음 요청을 보내는 방식이라 요청 수가 응답 시간에 따라 정해진다. 이번에는 300초 동안 115,103건이었다(워밍업 20초에도 7,704건).
  - search_rare에서 1초 넘는 요청이 9건(4.9~5.7초) 있었다. 나머지 항목은 0건((3)절).


## (0) 측정 시작 시점의 app 컨테이너와 posts 인덱스

`<항목>/containers-before.txt`(데이터 준비 뒤, setup 로그인 직전의 docker inspect). 시작 시각은 UTC 원문과 KST.

| 항목 | app 시작 시각(UTC) | KST | 이미지 ID | restarts | OOM |
|---|---|---|---|---:|---|
| list_deep-r1 | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| list_deep-r2 | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| list_deep-r3 | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| list_first | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| search | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| search_two | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| search_rare | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |
| post_create | 2026-11-20T17:13:10.277664006Z | 2026-11-21 02:13:10 | `sha256:6c1b1d89d15816d30215dcc83b77714fff928d3471b53a91a4cba314e5f18125` | 0 | false |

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
| list_deep-r1 | 4000 | 0.00% | 200×4000 | 59.63 | 59.22 | 87.83 | 95.28 (표본 부족) | 112.34 | 0 | 2026-11-21 02:16:18 | 2026-11-21 02:29:38 | 0 | 오류 없음 |
| list_deep-r2 | 4000 | 0.00% | 200×4000 | 59.08 | 59.12 | 85.20 | 92.86 (표본 부족) | 108.70 | 0 | 2026-11-21 02:32:07 | 2026-11-21 02:45:27 | 0 | 오류 없음 |
| list_deep-r3 | 4001 | 0.00% | 200×4001 | 58.89 | 58.88 | 83.93 | 89.13 (표본 부족) | 100.39 | 0 | 2026-11-21 02:47:53 | 2026-11-21 03:01:14 | 0 | 오류 없음 |
| **list_deep 합산(3회)** | 12001 | 0.00% | 200×12001 | 59.20 | 59.07 | 85.31 | 93.16 | 112.34 | 0 | 2026-11-21 02:16:18 | 2026-11-21 03:01:14 | 0/0/0 | 오류 없음 |
| list_first | 2011 | 0.00% | 200×2011 | 21.73 | 22.12 | 24.98 | 27.30 (표본 부족) | 42.82 | 0 | 2026-11-21 03:03:40 | 2026-11-21 03:05:55 | 0 | 오류 없음 |
| search | 2002 | 0.00% | 200×2002 | 171.20 | 169.06 | 193.12 | 219.70 (표본 부족) | 269.01 | 0 | 2026-11-21 03:08:21 | 2026-11-21 03:19:28 | 0 | 오류 없음 |
| search_two | 2002 | 0.00% | 200×2002 | 166.75 | 165.38 | 187.17 | 205.47 (표본 부족) | 277.40 | 0 | 2026-11-21 03:21:59 | 2026-11-21 03:33:06 | 0 | 오류 없음 |
| search_rare | 115103 | 0.00% | 200×115103 | 2.54 | 1.98 | 2.73 | 3.73 | 5686.14 | 0 | 2026-11-21 03:35:42 | 2026-11-21 03:40:46 | 0 | 오류 없음 |
| post_create | 2010 | 0.00% | 201×2010 | 8.83 | 9.29 | 11.96 | 14.64 (표본 부족) | 24.30 | 0 | 2026-11-21 03:43:20 | 2026-11-21 03:45:34 | 0 | 오류 없음 |

## (2) 측정 구간 pg_stat_statements — 호출 수 상위 쿼리

시나리오마다 워밍업 뒤 reset, 측정 직후 덤프. reset·덤프 쿼리 자신도 행으로 들어 있다.

### list_deep-r1 (측정 대상 요청 4000건, pgss 9행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 7835 | 0.094 | 737.3 | 156700 | 55212 | 17499 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 4000 | 31.820 | 127279.5 | 80000 | 7692750 | 58 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |
| 4000 | 19.177 | 76706.9 | 4000 | 60836000 | 0 | 0 | `select count(*) from posts p1_0` |
| 4000 | 0.016 | 64.6 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4000 | 0.002 | 8.4 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4000 | 0.002 | 7.1 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4000 | 0.001 | 5.0 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4000 | 0.001 | 4.4 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r1/pgss.csv`)

### list_deep-r2 (측정 대상 요청 4000건, pgss 12행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 7814 | 0.094 | 738.2 | 156280 | 55077 | 17387 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 4000 | 34.073 | 136290.2 | 80000 | 7774131 | 74 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |
| 4000 | 17.951 | 71803.6 | 4000 | 60836000 | 0 | 0 | `select count(*) from posts p1_0` |
| 4000 | 0.017 | 66.9 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4000 | 0.002 | 7.7 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4000 | 0.002 | 7.1 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4000 | 0.001 | 4.8 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4000 | 0.001 | 4.2 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r2/pgss.csv`)

### list_deep-r3 (측정 대상 요청 4001건, pgss 9행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 7837 | 0.098 | 769.2 | 156740 | 55224 | 17458 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 4001 | 35.039 | 140192.7 | 80020 | 7765108 | 56 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |
| 4001 | 17.041 | 68181.3 | 4001 | 60851209 | 0 | 0 | `select count(*) from posts p1_0` |
| 4001 | 0.018 | 71.0 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 4001 | 0.002 | 7.9 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 4001 | 0.002 | 6.9 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 4001 | 0.001 | 5.0 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 4001 | 0.001 | 4.5 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `list_deep-r3/pgss.csv`)

### list_first (측정 대상 요청 2011건, pgss 12행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2011 | 18.464 | 37130.9 | 2011 | 30585299 | 0 | 0 | `select count(*) from posts p1_0` |
| 2011 | 0.045 | 91.0 | 40220 | 14077 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 2011 | 0.005 | 9.8 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2011 | 0.002 | 3.3 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2011 | 0.002 | 3.3 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2011 | 0.001 | 2.6 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2011 | 0.001 | 2.2 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |
| 1794 | 0.019 | 34.2 | 35880 | 7176 | 0 | 0 | `select p1_0.id from posts p1_0 order by p1_0.created_at desc,p1_0.id desc offset $1 rows fetch first $2 rows only` |

(호출 수 상위 8개만 표시. 전체는 `list_first/pgss.csv`)

### search (측정 대상 요청 2002건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2002 | 164.158 | 328645.0 | 2002 | 400400000 | 368383560 | 0 | `select count(*) from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\'` |
| 2002 | 0.055 | 110.8 | 40040 | 14014 | 87 | 0 | `select p1_0.id from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\' order by p1_0.created_at desc,p1_0.id desc fetch first $3 rows only` |
| 2002 | 0.044 | 88.5 | 40040 | 14014 | 75 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 2002 | 0.018 | 35.3 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2002 | 0.002 | 3.5 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2002 | 0.002 | 3.2 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2002 | 0.001 | 2.0 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2002 | 0.001 | 1.8 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `search/pgss.csv`)

### search_two (측정 대상 요청 2002건, pgss 11행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 2002 | 159.776 | 319871.3 | 2002 | 400400000 | 368383547 | 0 | `select count(*) from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\'` |
| 2002 | 0.061 | 121.4 | 40040 | 14014 | 85 | 0 | `select p1_0.id from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\' order by p1_0.created_at desc,p1_0.id desc fetch first $3 rows only` |
| 2002 | 0.043 | 86.3 | 40040 | 14014 | 72 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$ …` |
| 2002 | 0.019 | 37.1 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 2002 | 0.002 | 3.3 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21)` |
| 2002 | 0.002 | 3.3 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by pl1_0.post_id` |
| 2002 | 0.001 | 2.1 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20) group by c1_0.post_id` |
| 2002 | 0.001 | 1.7 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` |

(호출 수 상위 8개만 표시. 전체는 `search_two/pgss.csv`)

### search_rare (측정 대상 요청 115103건, pgss 15행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 222171 | 0.005 | 1149.6 | 222171 | 888684 | 19280 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1)` |
| 115103 | 0.814 | 93700.3 | 115104 | 10267923 | 1961267 | 0 | `select p1_0.id from posts p1_0 where lower(p1_0.title) like $1 escape '\' or lower(p1_0.content) like $2 escape '\' order by p1_0.created_at desc,p1_0.id desc fetch first $3 rows only` |
| 115103 | 0.002 | 178.2 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |
| 115102 | 0.001 | 95.2 | 0 | 0 | 0 | 0 | `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1) group by pl1_0.post_id` |
| 115102 | 0.001 | 86.7 | 0 | 0 | 0 | 0 | `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2)` |
| 115102 | 0.001 | 80.8 | 0 | 0 | 0 | 0 | `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1) group by c1_0.post_id` |
| 115102 | 0.001 | 70.6 | 0 | 0 | 0 | 0 | `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` |
| 2 | 0.015 | 0.0 | 4 | 16 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id in ($1 /*, ... */)` |

(호출 수 상위 8개만 표시. 전체는 `search_rare/pgss.csv`)

### post_create (측정 대상 요청 2010건, 보조 요청 2010건, pgss 10행)

| calls | mean_exec_time(ms) | total_exec_time(ms) | rows | 읽은 블록(hit+read) | 그중 read | temp 블록(read+written) | 쿼리 |
|---:|---:|---:|---:|---:|---:|---:|---|
| 4020 | 0.025 | 100.4 | 4020 | 16080 | 0 | 0 | `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modified_by,p1_0.nickname,p1_0.title,p1_0.views from posts p1_0 where p1_0.id=$1` |
| 4020 | 0.001 | 5.0 | 0 | 0 | 0 | 0 | `BEGIN` |
| 2010 | 0.378 | 760.1 | 2010 | 39393 | 223 | 0 | `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) values ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *` |
| 2010 | 0.202 | 405.5 | 2010 | 45192 | 0 | 0 | `delete from posts where id=$1` |
| 2010 | 0.156 | 314.2 | 2010 | 17308 | 0 | 0 | `insert into post_tags (post_id,tag) values ($1,$2)` |
| 2010 | 0.050 | 99.8 | 2010 | 6030 | 0 | 0 | `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.updated_at,a1_0.username,a1_0.version from accounts a1_0 where a1_0.id=$1` |
| 2010 | 0.041 | 83.1 | 2010 | 9021 | 0 | 0 | `delete from post_tags where post_id=$1` |
| 2010 | 0.018 | 36.5 | 0 | 0 | 0 | 0 | `BEGIN READ ONLY` |

(호출 수 상위 8개만 표시. 전체는 `post_create/pgss.csv`)

## (3) 1초 넘는 요청

k6 원본 포인트(`points.json.gz`)의 `http_req_duration` > 1000ms 건수와, 같은 측정 구간(시작~종료 ±2초)의 앱 로그 `RequestLoggingFilter` 줄(`elapsedMs`) 대조. k6 포인트와 앱 로그 줄은 같은 method·uri, 완료 시각 차 2초 이내에서 걸린 시간이 가장 가까운 줄끼리 1:1로 짝지었다(`slow.py`).

| 항목 | api 태그 | 요청 수 | k6 1초 초과 건수 | 1초 초과 중 최대(ms) | 앱 로그 elapsedMs 1초 초과 줄 수(같은 method·uri, 측정 구간) | k6 1초 초과 중 앱 로그에도 1초 초과로 찍힌 건수 | 앱 로그에는 1초 이하로 찍힌 건수 | 짝이 되는 앱 로그 줄 없음 | k6−앱 시간 차(ms) 중앙값 / 최대 | 판정 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|---|
| list_deep-r1 | list_deep | 4000 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |
| list_deep-r2 | list_deep | 4000 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |
| list_deep-r3 | list_deep | 4001 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |
| list_first | list_first | 2011 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |
| search | search | 2002 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |
| search_two | search_two | 2002 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |
| search_rare | search_rare | 115103 | 9 | 5686.14 | 10 | 9 | 0 | 0 | 40.7 / 50.3 | 모두 찍힘 |
| post_create | post_create | 2010 | 0 | 0.00 | 0 | 0 | 0 | 0 | - | - |

측정 구간 안 RequestLoggingFilter 줄 수: list_deep-r1 4006, list_deep-r2 4006, list_deep-r3 4011, list_first 2037, search 2005, search_two 2007, search_rare 115104, post_create 4076

- 1초 넘는 요청은 search_rare에만 9건(115,103건 중, 모두 200) 있었고 9건 모두 앱 로그에도 1초 초과로 찍혔다. 나머지 7개 항목은 k6·앱 로그 모두 0건.
- search_rare 9건 (k6 완료 시각 KST, k6 ms → 앱 로그 elapsedMs):

| k6 완료 시각 | k6(ms) | 앱 로그 elapsedMs |
|---|---:|---:|
| 03:36:17.344 | 5608.28 | 5643.165 |
| 03:36:26.857 | 4887.24 | 4850.747 |
| 03:37:06.320 | 5538.79 | 5488.509 |
| 03:37:27.115 | 5483.77 | 5443.023 |
| 03:37:46.125 | 5272.92 | 5229.427 |
| 03:39:50.633 | 5686.14 | 5662.554 |
| 03:40:18.771 | 5611.74 | 5640.020 |
| 03:40:27.251 | 5223.41 | 5178.390 |
| 03:40:46.040 | 5532.72 | 5491.181 |

- 앱 로그의 1초 초과 줄이 10줄로 k6보다 1줄 많은 것은 측정 시작(03:35:42) 직전 워밍업 구간의 요청 1건(로그 시각 03:35:41.298 KST, elapsedMs=5540.480)이 ±2초 창에 들어와서다. 워밍업은 결과에서 제외되므로 k6 9건에는 없다.
- 앱 로그 uri에는 쿼리 문자열이 없고 k6 포인트에는 url 태그가 없어(`prom.env`가 뺌) 느린 9건의 keyword는 알 수 없다.
