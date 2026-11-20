# 20261120-per-api-pgss — API별 DB 읽기·쓰기량 (pg_stat_statements)

- 대상: `pf-target` (pf-target, compose `postforge-bench`), PostgreSQL 18.4, pg_stat_statements 1.12 (`track=top`, `max=5000`, `track_io_timing=on`). 측정 구간마다 `dealloc=0`.
- 시나리오: `20261117-1050-deep-repeat/api.js`의 A 11개 + B 15개 = 26개. 반복 1회. 시나리오마다 k6를 따로 실행.
- 데이터: 시나리오마다 seed.sql → extend.sh 1000 1000000 → Redis flushall → VACUUM ANALYZE posts → CHECKPOINT → 건수 확인(26번 모두 1,000,000) → 30초 대기.
- 부하: constant-arrival-rate. list_deep 5/s×400초, search 3/s×667초, 나머지 15/s×134초. (15×134=2010이라 요청 수는 2,000이 아니라 2,001~2,011건.)
- 전체 시각: 2026-11-20 09:48:32 ~ 11:41:15 KST.
- 파일: 시나리오 폴더마다 `pgss.csv`(측정 구간 pg_stat_statements 전체), `points.json.gz`(k6 원본 포인트), `summary.json`, `screen.txt`, `warmup.txt`, `prep.txt`, `docker-stats-before/after.txt`, `containers-before/after.txt`, `app.log`, `postgres.log`, `prepare.log`, `pgss-reset.txt`, `pgss-info.txt`. 실행 스크립트는 `run.sh`, `api.js`, `prep.js`, `extend.sh`, 집계는 `analyze.py`(+`unexplained.txt`).

## setup 쿼리를 측정 구간에서 뺀 방법

k6 실행을 셋으로 나눴다.

1. `prep.js` — 원본 `setup()`(로그인 600건, B 그룹은 댓글 1건 + 글·댓글 좋아요 각 300건)만 실행하고 결과 `{T, C}`를 `tokens.json`으로 남긴다.
2. 워밍업 — `api.js`를 같은 시나리오·같은 속도로 20초. 출력(-o) 없이 돌려 Prometheus·결과에 남기지 않았다(`warmup.txt`에 화면만).
3. `select pg_stat_statements_reset()` → 측정 — `api.js`를 `-o experimental-prometheus-rw -o json`으로 실행. 끝나자마자 pgss를 csv로 덤프.

`api.js`에서 바꾼 것은 (a) 시나리오를 `SCN` 하나만 등록, (b) 실행 시간을 `DUR`로 받음, (c) `setup()`이 `tokens.json`을 읽어 그대로 돌려줌, 이 셋뿐이다. 요청 함수(경로·본문·헤더·계정 고르는 방식)는 그대로다. 따라서 측정 구간 pgss에는 setup·워밍업 쿼리가 없다. 다만:

- **시나리오 반복 안의 보조(aux) 요청은 측정 구간에 들어 있다.** reissue·logout의 로그인, post_update/post_delete·comment_*의 사전 생성과 사후 삭제, *_password의 비밀번호 되돌리기 등이다. pgss로는 가를 수 없어 (2)(3)의 "요청 1건당" 값에 섞여 있다. (1) 표의 "보조 요청 수"를 함께 볼 것.
- reset 문 자체(`select 'reset_at', now(), pg_stat_statements_reset()`, 1회)가 csv에 남는다. "측정 도구"로 표시하고 합에서 뺐다.
- reset부터 k6 첫 요청까지 약 1초, k6 마지막 요청부터 덤프까지 1초 미만의 빈틈이 있다(그 사이 요청은 없음).

## 읽을 때 알아둘 것 (이상 징후)

1. **좋아요·취소 4개 시나리오는 측정 구간에서 실제로 행을 바꾸지 않았다.** post_like·comment_like는 새로 누를 수 있는 계정이 299개(300~598번)뿐인데 워밍업 301건이 이를 다 써서, 측정 구간의 INSERT … ON CONFLICT DO NOTHING 2009건·2008건이 모두 `rows=0`이다. post_unlike·comment_unlike도 워밍업이 300개를 다 취소해서 측정 구간의 delete 2010건이 모두 `rows=0`이다. 응답은 200이지만 "이미 누름/이미 없음" 경로만 잰 값이다(wal_bytes가 거의 0인 이유). 워밍업이 없었어도 2,000건 중 처음 약 300건만 실제 변경이다.
2. **닉네임 변경 409**: account_nickname 300건, profile_nickname 299건(측정 시작 0.7~20.6초 구간). 닉네임이 `<접두사><계정>x<반복 번호>`인데 워밍업과 측정이 별도 k6 실행이라 반복 번호가 둘 다 0부터 시작해, 측정 첫 300건이 워밍업 때 넣은 닉네임과 같아 DUPLICATE_NICKNAME이 됐다. 이 두 시나리오의 1건당 값은 성공 85%·중복 15%가 섞인 평균이다(update는 1711·1712회).
3. **좋아요 429**: post_like 2건, comment_like 2건, comment_unlike 1건. 모두 측정 시작 1초 안(TOO_MANY_REQUESTS). 워밍업 마지막 요청과 같은 계정이 측정 첫 요청을 보낸 경우로 보인다(추정).
4. **약 2초짜리 응답**: account_password(측정 대상 26건, 보조 23건), profile_password(23건, 28건), profile_get 3건, comment_unlike 2건이 2.0~2.15초였다. 10초 간격(시작 후 x2.4초 또는 x3.4초 지점)으로 생겼다. 같은 구간 앱 로그의 `elapsedMs` 최댓값은 262ms/158ms/153ms라서 앱 처리 시간 밖에서 생긴 지연이다. 원인은 확인하지 않았다. 이 때문에 *_password의 p99가 2.1초이고, profile_get·comment_unlike는 평균이 p99보다 크다.
5. **조회수 동기화(예약 작업)가 측정 구간에 걸린 시나리오**: detail(`update posts set views` 520회 + BEGIN 520회, wal 13.4MB), detail_hot(1회 + BEGIN 1회). "요청 외"로 표시하고 (2)의 합에서 뺐다. 다른 시나리오의 "요청 외"는 커넥션 풀이 새 연결을 맺을 때의 `SET application_name`뿐이다.
6. **COMMIT이 pgss에 거의 없다**: BEGIN/BEGIN READ ONLY는 요청마다 잡히는데 COMMIT은 26개 시나리오 통틀어 7회, ROLLBACK은 14회뿐이다. 그래서 "쿼리 수(BEGIN/COMMIT 등 포함)"에는 사실상 COMMIT이 빠져 있고, COMMIT 시점에 드는 시간·WAL도 합에 없다.
7. list_deep은 글 목록 본문 조회가 두 종류로 잡혔다(한쪽 1952회, 다른 쪽은 list_first와 같은 문장 2001회 — (3) 참고).
8. pf-target에 11월 13일 10:53부터 떠 있는 `~/pf-mon/mon.sh ds10000-r100`(1초 간격 docker stats 반복 + vmstat, vmstat 하나 더)이 측정 내내 돌고 있었다. 이번 회차가 띄운 것이 아니라 건드리지 않았다.
9. postgres 컨테이너는 측정 시작 3분 전(09:45:27)에 다시 뜬 상태였다. 측정 중 컨테이너 재시작·OOM 없음, 앱 무응답 없음, k6 비정상 종료 없음, 보내지 못한 요청 0, 앱 ERROR 로그 0줄, PostgreSQL ERROR/FATAL 0줄. setup~측정 끝은 최대 search 약 700초로 토큰 수명 900초 안이다.
10. 본 측정 전에 스크립트 점검으로 prep.js(B) 1회와 comment_like 2초(약 30건)를 2번 돌렸다(첫 번은 내 스크립트 오류로 요청 없이 끝남, `problems.log`). 그 뒤 시나리오마다 데이터를 새로 넣었으므로 결과에는 남지 않는다.
11. Mac 스왑은 이 VM에서 볼 수 없다. 측정 시간대(09:48~11:41) Mac 스왑 증가 여부는 확인되지 않았다.

(1) 표의 "오류"는 `problems.log`에서 그 시나리오에 해당하는 줄 수다(실패 요청과 그에 따른 앱 WARN 로그가 각각 한 줄).


## (1) 시나리오별 결과 (반복 1)

응답 시간은 `api:<시나리오>` 태그가 붙은 측정 대상 요청만 집계(ms). 보조 요청은 스크립트가 측정 대상 요청을 만들기 위해 같은 반복 안에서 보내는 `api:aux` 요청(괄호 안은 상태 코드별 개수).

| 시나리오 | 요청 수 | 실패율 | 상태 코드별 개수 | 평균 | p50 | p95 | p99 | 보내지 못한 요청 | 시작 | 종료 | 보조 요청 수 | 오류 |
|---|---:|---:|---|---:|---:|---:|---:|---:|---|---|---|---|
| login | 2010 | 0.00% | 200×2010 | 54.89 | 54.38 | 57.24 | 63.47 | 0 | 09:49:53 | 09:52:07 | 0 | 오류 없음 |
| reissue | 2011 | 0.00% | 200×2011 | 1.11 | 0.95 | 1.72 | 3.29 | 0 | 09:53:41 | 09:55:56 | 2011 (200×2011) | 오류 없음 |
| logout | 2010 | 0.00% | 204×2010 | 0.59 | 0.54 | 0.77 | 1.12 | 0 | 09:57:30 | 09:59:45 | 2010 (200×2010) | 오류 없음 |
| list_first | 2010 | 0.00% | 200×2010 | 22.15 | 22.22 | 25.03 | 27.52 | 0 | 10:01:18 | 10:03:33 | 0 | 오류 없음 |
| list_deep | 2001 | 0.00% | 200×2001 | 256.06 | 253.00 | 452.27 | 526.97 | 0 | 10:05:07 | 10:11:47 | 0 | 오류 없음 |
| search | 2002 | 0.00% | 200×2002 | 176.20 | 173.11 | 204.37 | 240.78 | 0 | 10:13:22 | 10:24:30 | 0 | 오류 없음 |
| detail | 2010 | 0.00% | 200×2010 | 9.11 | 9.47 | 11.51 | 13.63 | 0 | 10:26:05 | 10:28:19 | 0 | 오류 없음 |
| detail_hot | 2010 | 0.00% | 200×2010 | 7.16 | 7.51 | 8.86 | 10.05 | 0 | 10:29:57 | 10:32:11 | 0 | 오류 없음 |
| post_create | 2011 | 0.00% | 201×2011 | 6.89 | 7.25 | 8.67 | 10.20 | 0 | 10:33:49 | 10:36:04 | 2011 (204×2011) | 오류 없음 |
| post_update | 2011 | 0.00% | 200×2011 | 5.44 | 5.66 | 7.51 | 9.44 | 0 | 10:37:40 | 10:39:55 | 4022 (201×2011, 204×2011) | 오류 없음 |
| post_delete | 2010 | 0.00% | 204×2010 | 5.76 | 5.82 | 7.83 | 10.34 | 0 | 10:41:27 | 10:43:42 | 2010 (201×2010) | 오류 없음 |
| post_like | 2011 | 0.10% | 200×2009, 429×2 | 7.50 | 7.79 | 9.69 | 13.04 | 0 | 10:45:18 | 10:47:32 | 0 | 2건 |
| post_unlike | 2010 | 0.00% | 200×2010 | 6.65 | 6.95 | 8.27 | 9.79 | 0 | 10:49:06 | 10:51:20 | 0 | 오류 없음 |
| comment_list | 2010 | 0.00% | 200×2010 | 7.50 | 7.82 | 9.47 | 11.86 | 0 | 10:52:54 | 10:55:08 | 0 | 오류 없음 |
| comment_create | 2010 | 0.00% | 201×2010 | 7.51 | 7.89 | 9.32 | 10.80 | 0 | 10:56:41 | 10:58:56 | 2010 (204×2010) | 오류 없음 |
| comment_reply | 2011 | 0.00% | 201×2011 | 5.37 | 5.57 | 7.47 | 9.48 | 0 | 11:00:29 | 11:02:44 | 4022 (201×2011, 204×2011) | 오류 없음 |
| comment_update | 2011 | 0.00% | 200×2011 | 5.05 | 5.20 | 7.03 | 8.98 | 0 | 11:04:18 | 11:06:32 | 4022 (201×2011, 204×2011) | 오류 없음 |
| comment_delete | 2010 | 0.00% | 204×2010 | 5.18 | 5.27 | 7.21 | 8.64 | 0 | 11:08:07 | 11:10:21 | 2010 (201×2010) | 오류 없음 |
| comment_like | 2010 | 0.10% | 200×2008, 429×2 | 7.72 | 7.90 | 10.15 | 12.59 | 0 | 11:11:55 | 11:14:10 | 0 | 2건 |
| comment_unlike | 2011 | 0.05% | 200×2010, 429×1 | 9.17 | 7.46 | 9.07 | 11.40 | 0 | 11:15:44 | 11:17:59 | 0 | 2건 |
| account_get | 2011 | 0.00% | 200×2011 | 5.79 | 6.02 | 7.33 | 9.05 | 0 | 11:19:33 | 11:21:47 | 0 | 오류 없음 |
| account_nickname | 2011 | 14.92% | 204×1711, 409×300 | 7.97 | 8.37 | 9.79 | 11.10 | 0 | 11:23:21 | 11:25:35 | 0 | 2건 |
| account_password | 2011 | 0.00% | 204×2011 | 148.99 | 122.83 | 137.81 | 2103.16 | 0 | 11:27:08 | 11:29:24 | 2011 (204×2011) | 오류 없음 |
| profile_get | 2010 | 0.00% | 200×2010 | 8.70 | 5.96 | 7.15 | 8.27 | 0 | 11:30:58 | 11:33:14 | 0 | 오류 없음 |
| profile_nickname | 2011 | 14.87% | 204×1712, 409×299 | 11.15 | 8.53 | 10.08 | 12.82 | 0 | 11:34:53 | 11:37:07 | 0 | 2건 |
| profile_password | 2010 | 0.00% | 204×2010 | 145.11 | 122.74 | 134.78 | 2100.49 | 0 | 11:38:47 | 11:41:01 | 2010 (204×2010) | 오류 없음 |

## (2) 시나리오별 DB (pg_stat_statements, 측정 구간)

측정 대상 요청 1건당 값(= 측정 구간 pgss 합 ÷ 측정 대상 요청 수). 측정 도구 쿼리(reset)와 '요청 외'로 표시한 쿼리는 뺐다. **보조 요청이 있는 시나리오는 보조 요청의 쿼리가 합에 섞여 있다**(pgss로는 가를 수 없음).

| 시나리오 | 요청 수 | 보조 요청 수 | 1건당 쿼리 수(BEGIN/COMMIT 등 포함) | 1건당 쿼리 수(제외) | 1건당 읽은 블록(hit+read) | 그중 read | dirtied | written | wal_bytes | DB 실행 시간 합(ms) | 1건당 DB 실행 시간(ms) | temp 블록(합) | 요청 외 쿼리 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| login | 2010 | 0 | 2.00 | 1.00 | 6.0 | 0.00 | 0.00 | 0.00 | 0 | 29.8 | 0.015 | 0 | 0종 0회 |
| reissue | 2011 | 2011 | 4.00 | 2.00 | 12.0 | 0.00 | 0.00 | 0.00 | 0 | 54.2 | 0.027 | 0 | 0종 0회 |
| logout | 2010 | 2010 | 2.00 | 1.00 | 6.0 | 0.00 | 0.00 | 0.00 | 0 | 29.8 | 0.015 | 0 | 0종 0회 |
| list_first | 2010 | 0 | 7.00 | 6.00 | 2781.9 | 0.00 | 0.00 | 0.00 | 0 | 39054.4 | 19.430 | 0 | 0종 0회 |
| list_deep | 2001 | 0 | 7.98 | 6.98 | 106984.8 | 106382.01 | 0.00 | 0.00 | 0 | 501642.5 | 250.696 | 0 | 1종 3회 |
| search | 2002 | 0 | 7.00 | 6.00 | 200007.0 | 183997.22 | 0.00 | 0.00 | 0 | 340384.5 | 170.022 | 0 | 1종 3회 |
| detail | 2010 | 0 | 6.00 | 5.00 | 4.0 | 1.57 | 0.00 | 0.00 | 0 | 863.9 | 0.430 | 0 | 2종 1040회 |
| detail_hot | 2010 | 0 | 6.00 | 5.00 | 4.0 | 0.00 | 0.00 | 0.00 | 0 | 275.4 | 0.137 | 0 | 2종 2회 |
| post_create | 2011 | 2011 | 11.00 | 8.00 | 56.6 | 0.02 | 0.03 | 0.02 | 895 | 1235.0 | 0.614 | 0 | 1종 2회 |
| post_update | 2011 | 4022 | 18.00 | 13.00 | 91.5 | 0.02 | 0.03 | 0.02 | 1360 | 1666.4 | 0.829 | 0 | 1종 2회 |
| post_delete | 2010 | 2010 | 11.00 | 8.00 | 55.8 | 0.02 | 0.03 | 0.02 | 902 | 1250.8 | 0.622 | 0 | 1종 3회 |
| post_like | 2011 | 0 | 4.00 | 3.00 | 24.0 | 0.00 | 0.00 | 0.00 | 3 | 675.8 | 0.336 | 0 | 0종 0회 |
| post_unlike | 2010 | 0 | 4.00 | 3.00 | 5.2 | 0.00 | 0.00 | 0.00 | 0 | 207.3 | 0.103 | 0 | 0종 0회 |
| comment_list | 2010 | 0 | 6.00 | 5.00 | 13.0 | 0.00 | 0.00 | 0.00 | 0 | 564.5 | 0.281 | 0 | 0종 0회 |
| comment_create | 2010 | 2010 | 11.00 | 8.00 | 75.1 | 0.00 | 0.01 | 0.01 | 519 | 1355.9 | 0.675 | 0 | 0종 0회 |
| comment_reply | 2011 | 4022 | 19.00 | 15.00 | 164.6 | 0.00 | 0.02 | 0.02 | 1099 | 2125.9 | 1.057 | 0 | 1종 1회 |
| comment_update | 2011 | 4022 | 16.00 | 11.00 | 90.0 | 0.00 | 0.01 | 0.01 | 652 | 1575.4 | 0.783 | 0 | 1종 1회 |
| comment_delete | 2010 | 2010 | 11.00 | 8.00 | 72.1 | 0.00 | 0.01 | 0.01 | 519 | 1345.4 | 0.669 | 0 | 1종 1회 |
| comment_like | 2010 | 0 | 4.00 | 3.00 | 18.0 | 0.00 | 0.00 | 0.00 | 3 | 700.7 | 0.349 | 0 | 0종 0회 |
| comment_unlike | 2011 | 0 | 4.00 | 3.00 | 6.7 | 0.00 | 0.00 | 0.00 | 0 | 268.7 | 0.134 | 0 | 0종 0회 |
| account_get | 2011 | 0 | 2.00 | 1.00 | 6.0 | 0.00 | 0.00 | 0.00 | 0 | 213.6 | 0.106 | 0 | 0종 0회 |
| account_nickname | 2011 | 0 | 3.85 | 2.85 | 26.3 | 0.00 | 0.00 | 0.00 | 538 | 645.2 | 0.321 | 0 | 1종 1회 |
| account_password | 2011 | 2011 | 6.00 | 4.00 | 24.2 | 0.00 | 0.00 | 0.00 | 513 | 166.3 | 0.083 | 0 | 1종 2회 |
| profile_get | 2010 | 0 | 2.00 | 1.00 | 6.0 | 0.00 | 0.00 | 0.00 | 0 | 206.3 | 0.103 | 0 | 1종 1회 |
| profile_nickname | 2011 | 0 | 3.85 | 2.85 | 26.3 | 0.00 | 0.00 | 0.00 | 539 | 661.4 | 0.329 | 0 | 1종 1회 |
| profile_password | 2010 | 2010 | 6.00 | 4.00 | 24.1 | 0.00 | 0.00 | 0.00 | 510 | 156.9 | 0.078 | 0 | 0종 0회 |

## (3) 시나리오별 호출 수 상위 쿼리


#### login (측정 대상 요청 2010건, pgss 3행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2010 | 1.000 | 12060 | 0 | 0 | 0.0118 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0030 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1338 | 측정 도구(reset) |

#### reissue (측정 대상 요청 2011건, 보조 요청 2011건, pgss 4행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `BEGIN READ ONLY` | 4022 | 2.000 | 0 | 0 | 0 | 0.0027 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2011 | 1.000 | 12066 | 0 | 0 | 0.0111 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2011 | 1.000 | 12066 | 0 | 0 | 0.0105 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1403 | 측정 도구(reset) |

#### logout (측정 대상 요청 2010건, 보조 요청 2010건, pgss 3행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2010 | 1.000 | 12060 | 0 | 0 | 0.0118 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0030 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1223 | 측정 도구(reset) |

#### list_first (측정 대상 요청 2010건, pgss 8행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select count(p1_0.id) from posts p1_0 where 1=1` | 2010 | 1.000 | 5539551 | 0 | 0 | 19.3381 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2010 | 1.000 | 52042 | 0 | 0 | 0.0796 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0040 |  |
| `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0028 |  |
| `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,` | 2010 | 1.000 | 0 | 0 | 0 | 0.0020 |  |
| `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` | 2010 | 1.000 | 0 | 0 | 0 | 0.0019 |  |
| `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12` | 2010 | 1.000 | 0 | 0 | 0 | 0.0017 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1038 | 측정 도구(reset) |

#### list_deep (측정 대상 요청 2001건, pgss 10행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2001 | 1.000 | 208553147 | 208091977 | 0 | 219.2227 |  |
| `select count(p1_0.id) from posts p1_0 where 1=1` | 2001 | 1.000 | 5509581 | 4772070 | 0 | 31.4001 |  |
| `BEGIN READ ONLY` | 2001 | 1.000 | 0 | 0 | 0 | 0.0073 |  |
| `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$1` | 2001 | 1.000 | 0 | 0 | 0 | 0.0051 |  |
| `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12` | 2001 | 1.000 | 0 | 0 | 0 | 0.0033 |  |
| `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,` | 2001 | 1.000 | 0 | 0 | 0 | 0.0028 |  |
| `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` | 2001 | 1.000 | 0 | 0 | 0 | 0.0024 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 1952 | 0.976 | 13771 | 6346 | 0 | 0.0535 |  |
| `SET application_name = $1` | 3 | 0.001 | 0 | 0 | 0 | 0.0068 | **요청 외(예약 작업 등)** |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1668 | 측정 도구(reset) |

#### search (측정 대상 요청 2002건, pgss 10행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select count(p1_0.id) from posts p1_0 where lower(p1_0.title) like $1 escape '' or lower(p1_0.content) like $2 escape ''` | 2002 | 1.000 | 400399999 | 368362354 | 0 | 169.8715 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2002 | 1.000 | 14014 | 81 | 0 | 0.1226 |  |
| `BEGIN READ ONLY` | 2002 | 1.000 | 0 | 0 | 0 | 0.0153 |  |
| `select pl1_0.post_id from post_like pl1_0 where pl1_0.account_id=$1 and pl1_0.post_id in ($2,$3,$4,$5,$6,$7,$8,$9,$10,$1` | 2002 | 1.000 | 0 | 0 | 0 | 0.0063 |  |
| `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id = any ($1)` | 2002 | 1.000 | 0 | 0 | 0 | 0.0022 |  |
| `select c1_0.post_id,count(c1_0.id) from comments c1_0 where c1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,` | 2002 | 1.000 | 0 | 0 | 0 | 0.0022 |  |
| `select pl1_0.post_id,count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id in ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12` | 2002 | 1.000 | 0 | 0 | 0 | 0.0021 |  |
| `SET application_name = $1` | 3 | 0.001 | 0 | 0 | 0 | 0.0086 | **요청 외(예약 작업 등)** |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1463 | 측정 도구(reset) |
| `COMMIT` | 1 | 0.000 | 0 | 0 | 0 | 0.0008 |  |

#### detail (측정 대상 요청 2010건, pgss 9행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2010 | 1.000 | 8040 | 3160 | 392 | 0.3599 |  |
| `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0240 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0216 |  |
| `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0103 |  |
| `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` | 2010 | 1.000 | 0 | 0 | 0 | 0.0073 |  |
| `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0068 |  |
| `update posts p1_0 set views=$1 where p1_0.id=$2` | 520 | 0.259 | 10088 | 525 | 13441858 | 0.0824 | **요청 외(예약 작업 등)** |
| `BEGIN` | 520 | 0.259 | 0 | 0 | 0 | 0.0001 | **요청 외(예약 작업 등)** |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1055 | 측정 도구(reset) |

#### detail_hot (측정 대상 요청 2010건, pgss 9행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2010 | 1.000 | 8043 | 0 | 56 | 0.0628 |  |
| `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0261 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0219 |  |
| `select count(c1_0.id) from comments c1_0 where c1_0.post_id=$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0108 |  |
| `select t1_0.post_id,t1_0.tag from post_tags t1_0 where t1_0.post_id=$1` | 2010 | 1.000 | 0 | 0 | 0 | 0.0078 |  |
| `select pl1_0.id from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2 fetch first $3 rows only` | 2010 | 1.000 | 0 | 0 | 0 | 0.0076 |  |
| `update posts p1_0 set views=$1 where p1_0.id=$2` | 1 | 0.000 | 23 | 3 | 25844 | 3.6468 | **요청 외(예약 작업 등)** |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1059 | 측정 도구(reset) |
| `BEGIN` | 1 | 0.000 | 0 | 0 | 0 | 0.0022 | **요청 외(예약 작업 등)** |

#### post_create (측정 대상 요청 2011건, 보조 요청 2011건, pgss 11행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 4022 | 2.000 | 16088 | 0 | 0 | 0.0270 |  |
| `BEGIN` | 4022 | 2.000 | 0 | 0 | 0 | 0.0013 |  |
| `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) val` | 2011 | 1.000 | 26461 | 33 | 1095315 | 0.1996 |  |
| `delete from posts where id=$1` | 2011 | 1.000 | 36083 | 0 | 108594 | 0.1175 |  |
| `insert into post_tags (post_id,tag) values ($1,$2)` | 2011 | 1.000 | 17343 | 0 | 484765 | 0.0859 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 2011 | 1.000 | 6033 | 0 | 0 | 0.0572 |  |
| `delete from post_tags where post_id=$1` | 2011 | 1.000 | 11900 | 0 | 110854 | 0.0520 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 2011 | 1.000 | 0 | 0 | 0 | 0.0275 |  |
| `BEGIN READ ONLY` | 2011 | 1.000 | 0 | 0 | 0 | 0.0178 |  |
| `SET application_name = $1` | 2 | 0.001 | 0 | 0 | 0 | 0.0198 | **요청 외(예약 작업 등)** |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1103 | 측정 도구(reset) |

#### post_update (측정 대상 요청 2011건, 보조 요청 4022건, pgss 12행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 8044 | 4.000 | 32606 | 0 | 116208 | 0.0281 |  |
| `BEGIN` | 6033 | 3.000 | 0 | 0 | 0 | 0.0009 |  |
| `insert into post_tags (post_id,tag) values ($1,$2)` | 4022 | 2.000 | 35629 | 0 | 875725 | 0.0725 |  |
| `delete from post_tags where post_id=$1` | 4022 | 2.000 | 29055 | 0 | 224326 | 0.0452 |  |
| `BEGIN READ ONLY` | 4022 | 2.000 | 0 | 0 | 0 | 0.0152 |  |
| `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) val` | 2011 | 1.000 | 26442 | 16 | 965824 | 0.1968 |  |
| `delete from posts where id=$1` | 2011 | 1.000 | 38664 | 0 | 108594 | 0.1033 |  |
| `update posts set content=$1,like_count=$2,modified_at=$3,modified_by=$4,nickname=$5,title=$6,views=$7 where id=$8` | 2011 | 1.000 | 15636 | 17 | 444481 | 0.0691 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 2011 | 1.000 | 6033 | 0 | 0 | 0.0553 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 2011 | 1.000 | 0 | 0 | 0 | 0.0232 |  |
| `SET application_name = $1` | 2 | 0.001 | 0 | 0 | 0 | 0.0149 | **요청 외(예약 작업 등)** |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1077 | 측정 도구(reset) |

#### post_delete (측정 대상 요청 2010건, 보조 요청 2010건, pgss 12행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 4020 | 2.000 | 16080 | 0 | 0 | 0.0278 |  |
| `BEGIN` | 4020 | 2.000 | 0 | 0 | 0 | 0.0013 |  |
| `insert into posts (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,title,views) val` | 2010 | 1.000 | 26529 | 35 | 1110474 | 0.2058 |  |
| `delete from posts where id=$1` | 2010 | 1.000 | 35278 | 0 | 108540 | 0.1163 |  |
| `insert into post_tags (post_id,tag) values ($1,$2)` | 2010 | 1.000 | 17290 | 0 | 484357 | 0.0879 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 2010 | 1.000 | 6030 | 0 | 0 | 0.0569 |  |
| `delete from post_tags where post_id=$1` | 2010 | 1.000 | 10917 | 0 | 110414 | 0.0530 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 2010 | 1.000 | 6 | 0 | 0 | 0.0266 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0176 |  |
| `SET application_name = $1` | 3 | 0.001 | 0 | 0 | 0 | 0.0143 | **요청 외(예약 작업 등)** |
| `COMMIT` | 2 | 0.001 | 0 | 0 | 0 | 0.0020 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1025 | 측정 도구(reset) |

#### post_like (측정 대상 요청 2011건, pgss 6행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select count(*) from posts p1_0 where p1_0.id=$1` | 2011 | 1.000 | 10055 | 0 | 0 | 0.0656 |  |
| `BEGIN` | 2011 | 1.000 | 0 | 0 | 0 | 0.0021 |  |
| `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` | 2009 | 0.999 | 30135 | 0 | 0 | 0.1953 |  |
| `INSERT INTO post_like (post_id, account_id, created_at, modified_at, created_by, modified_by) VALUES ($1, $2, $3, $4, $5` | 2009 | 0.999 | 8042 | 0 | 6039 | 0.0734 |  |
| `ROLLBACK` | 2 | 0.001 | 0 | 0 | 0 | 0.0005 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.0892 | 측정 도구(reset) |

#### post_unlike (측정 대상 요청 2010건, pgss 5행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select count(*) from posts p1_0 where p1_0.id=$1` | 2010 | 1.000 | 10050 | 0 | 0 | 0.0679 |  |
| `delete from post_like pl1_0 where pl1_0.post_id=$1 and pl1_0.account_id=$2` | 2010 | 1.000 | 136 | 0 | 0 | 0.0216 |  |
| `select count(pl1_0.id) from post_like pl1_0 where pl1_0.post_id=$1` | 2010 | 1.000 | 170 | 0 | 0 | 0.0115 |  |
| `BEGIN` | 2010 | 1.000 | 0 | 0 | 0 | 0.0021 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1994 | 측정 도구(reset) |

#### comment_list (측정 대상 요청 2010건, pgss 7행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select cl1_0.comment_id,count(cl1_0.id) from comment_like cl1_0 where cl1_0.comment_id in ($1) group by cl1_0.comment_id` | 2010 | 1.000 | 8040 | 0 | 0 | 0.1053 |  |
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 2010 | 1.000 | 2010 | 0 | 0 | 0.0656 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2010 | 1.000 | 8040 | 0 | 0 | 0.0493 |  |
| `select cl1_0.comment_id from comment_like cl1_0 where cl1_0.account_id=$1 and cl1_0.comment_id in ($2)` | 2010 | 1.000 | 6030 | 0 | 0 | 0.0274 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0224 |  |
| `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified` | 2010 | 1.000 | 2010 | 0 | 0 | 0.0109 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.2118 | 측정 도구(reset) |

#### comment_create (측정 대상 요청 2010건, 보조 요청 2010건, pgss 10행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 4020 | 2.000 | 37194 | 0 | 4032 | 0.0538 |  |
| `BEGIN` | 4020 | 2.000 | 0 | 0 | 0 | 0.0013 |  |
| `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,pos` | 2010 | 1.000 | 40293 | 0 | 930802 | 0.2070 |  |
| `delete from comments where id=$1` | 2010 | 1.000 | 38217 | 0 | 108540 | 0.1579 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 2010 | 1.000 | 10544 | 0 | 112 | 0.0700 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 2010 | 1.000 | 6030 | 0 | 0 | 0.0596 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2010 | 1.000 | 8040 | 0 | 0 | 0.0393 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0186 |  |
| `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified` | 2010 | 1.000 | 10557 | 0 | 0 | 0.0119 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1149 | 측정 도구(reset) |

#### comment_reply (측정 대상 요청 2011건, 보조 요청 4022건, pgss 11행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 6033 | 3.000 | 63085 | 0 | 10952 | 0.0509 |  |
| `BEGIN` | 6033 | 3.000 | 0 | 0 | 0 | 0.0013 |  |
| `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,pos` | 4022 | 2.000 | 94882 | 0 | 1982206 | 0.1882 |  |
| `delete from comments where id=$1` | 4022 | 2.000 | 84834 | 0 | 217188 | 0.1054 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 4022 | 2.000 | 25960 | 0 | 224 | 0.0554 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 4022 | 2.000 | 12066 | 0 | 0 | 0.0447 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 4022 | 2.000 | 16088 | 0 | 0 | 0.0323 |  |
| `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified` | 4022 | 2.000 | 34016 | 0 | 0 | 0.0161 |  |
| `BEGIN READ ONLY` | 2011 | 1.000 | 0 | 0 | 0 | 0.0167 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1012 | 측정 도구(reset) |
| `SET application_name = $1` | 1 | 0.000 | 0 | 0 | 0 | 0.0105 | **요청 외(예약 작업 등)** |

#### comment_update (측정 대상 요청 2011건, 보조 요청 4022건, pgss 12행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 8044 | 4.000 | 63594 | 0 | 13040 | 0.0508 |  |
| `BEGIN` | 6033 | 3.000 | 0 | 0 | 0 | 0.0010 |  |
| `BEGIN READ ONLY` | 4022 | 2.000 | 0 | 0 | 0 | 0.0155 |  |
| `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,pos` | 2011 | 1.000 | 39899 | 0 | 932189 | 0.1947 |  |
| `delete from comments where id=$1` | 2011 | 1.000 | 32567 | 0 | 108594 | 0.1190 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 2011 | 1.000 | 7220 | 0 | 300 | 0.0628 |  |
| `update comments set content=$1,like_count=$2,modified_at=$3,modified_by=$4,nickname=$5,parent_id=$6,post_id=$7 where id=` | 2011 | 1.000 | 13345 | 0 | 257354 | 0.0622 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 2011 | 1.000 | 6033 | 0 | 0 | 0.0562 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2011 | 1.000 | 8044 | 0 | 0 | 0.0382 |  |
| `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified` | 2011 | 1.000 | 10274 | 0 | 0 | 0.0132 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1254 | 측정 도구(reset) |
| `SET application_name = $1` | 1 | 0.000 | 0 | 0 | 0 | 0.0156 | **요청 외(예약 작업 등)** |

#### comment_delete (측정 대상 요청 2010건, 보조 요청 2010건, pgss 11행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 4020 | 2.000 | 34986 | 0 | 4286 | 0.0546 |  |
| `BEGIN` | 4020 | 2.000 | 0 | 0 | 0 | 0.0013 |  |
| `insert into comments (account_id,content,created_at,created_by,like_count,modified_at,modified_by,nickname,parent_id,pos` | 2010 | 1.000 | 39894 | 0 | 930729 | 0.2111 |  |
| `delete from comments where id=$1` | 2010 | 1.000 | 37152 | 0 | 108540 | 0.1464 |  |
| `select c1_0.post_id,c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_a` | 2010 | 1.000 | 9452 | 0 | 112 | 0.0683 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,a1_0.status,a1_0.up` | 2010 | 1.000 | 6030 | 0 | 0 | 0.0587 |  |
| `select p1_0.id,p1_0.account_id,p1_0.content,p1_0.created_at,p1_0.created_by,p1_0.like_count,p1_0.modified_at,p1_0.modifi` | 2010 | 1.000 | 8040 | 0 | 0 | 0.0429 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0185 |  |
| `select r1_0.parent_id,r1_0.id,r1_0.account_id,r1_0.content,r1_0.created_at,r1_0.created_by,r1_0.like_count,r1_0.modified` | 2010 | 1.000 | 9453 | 0 | 0 | 0.0117 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1100 | 측정 도구(reset) |
| `SET application_name = $1` | 1 | 0.000 | 0 | 0 | 0 | 0.0170 | **요청 외(예약 작업 등)** |

#### comment_like (측정 대상 요청 2010건, pgss 6행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 2010 | 1.000 | 10050 | 0 | 0 | 0.0989 |  |
| `BEGIN` | 2010 | 1.000 | 0 | 0 | 0 | 0.0022 |  |
| `select count(cl1_0.id) from comment_like cl1_0 where cl1_0.comment_id=$1` | 2008 | 0.999 | 18072 | 0 | 0 | 0.1765 |  |
| `INSERT INTO comment_like (comment_id, account_id, created_at, modified_at, created_by, modified_by) VALUES ($1, $2, $3, ` | 2008 | 0.999 | 8037 | 0 | 6039 | 0.0711 |  |
| `ROLLBACK` | 2 | 0.001 | 0 | 0 | 0 | 0.0006 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.0884 | 측정 도구(reset) |

#### comment_unlike (측정 대상 요청 2011건, pgss 6행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select c1_0.id,c1_0.account_id,c1_0.content,c1_0.created_at,c1_0.created_by,c1_0.like_count,c1_0.modified_at,c1_0.modifi` | 2011 | 1.000 | 10055 | 0 | 0 | 0.0951 |  |
| `BEGIN` | 2011 | 1.000 | 0 | 0 | 0 | 0.0020 |  |
| `select count(cl1_0.id) from comment_like cl1_0 where cl1_0.comment_id=$1` | 2010 | 1.000 | 2160 | 0 | 0 | 0.0188 |  |
| `delete from comment_like cl1_0 where cl1_0.comment_id=$1 and cl1_0.account_id=$2` | 2010 | 1.000 | 1318 | 0 | 0 | 0.0177 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1049 | 측정 도구(reset) |
| `ROLLBACK` | 1 | 0.000 | 0 | 0 | 0 | 0.0013 |  |

#### account_get (측정 대상 요청 2011건, pgss 3행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2011 | 1.000 | 12066 | 0 | 0 | 0.0815 |  |
| `BEGIN READ ONLY` | 2011 | 1.000 | 0 | 0 | 0 | 0.0247 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1258 | 측정 도구(reset) |

#### account_nickname (측정 대상 요청 2011건, pgss 7행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2011 | 1.000 | 12096 | 0 | 90272 | 0.1016 |  |
| `select a1_0.id from accounts a1_0 where a1_0.nickname=$1 fetch first $2 rows only` | 2011 | 1.000 | 4322 | 0 | 0 | 0.0306 |  |
| `BEGIN` | 2011 | 1.000 | 0 | 0 | 0 | 0.0021 |  |
| `update accounts set email=$1,nickname=$2,password=$3,provider=$4,provider_id=$5,status=$6,updated_at=$7,username=$8,vers` | 1711 | 0.851 | 36542 | 0 | 992214 | 0.2193 |  |
| `ROLLBACK` | 3 | 0.001 | 0 | 0 | 0 | 0.0019 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.0870 | 측정 도구(reset) |
| `SET application_name = $1` | 1 | 0.000 | 0 | 0 | 0 | 0.0762 | **요청 외(예약 작업 등)** |

#### account_password (측정 대상 요청 2011건, 보조 요청 2011건, pgss 6행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `update accounts set email=$1,nickname=$2,password=$3,provider=$4,provider_id=$5,status=$6,updated_at=$7,username=$8,vers` | 4022 | 2.000 | 24446 | 0 | 1014139 | 0.0304 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 4022 | 2.000 | 24189 | 0 | 17698 | 0.0107 |  |
| `BEGIN` | 4022 | 2.000 | 0 | 0 | 0 | 0.0002 |  |
| `SET application_name = $1` | 2 | 0.001 | 0 | 0 | 0 | 0.0062 | **요청 외(예약 작업 등)** |
| `COMMIT` | 2 | 0.001 | 0 | 0 | 0 | 0.0004 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1265 | 측정 도구(reset) |

#### profile_get (측정 대상 요청 2010건, pgss 4행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2010 | 1.000 | 12060 | 0 | 0 | 0.0794 |  |
| `BEGIN READ ONLY` | 2010 | 1.000 | 0 | 0 | 0 | 0.0232 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1042 | 측정 도구(reset) |
| `SET application_name = $1` | 1 | 0.000 | 0 | 0 | 0 | 0.0215 | **요청 외(예약 작업 등)** |

#### profile_nickname (측정 대상 요청 2011건, pgss 7행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 2011 | 1.000 | 12103 | 0 | 89428 | 0.1049 |  |
| `select a1_0.id from accounts a1_0 where a1_0.nickname=$1 fetch first $2 rows only` | 2011 | 1.000 | 4325 | 0 | 0 | 0.0333 |  |
| `BEGIN` | 2011 | 1.000 | 0 | 0 | 0 | 0.0021 |  |
| `update accounts set email=$1,nickname=$2,password=$3,provider=$4,provider_id=$5,status=$6,updated_at=$7,username=$8,vers` | 1712 | 0.851 | 36559 | 0 | 995334 | 0.2214 |  |
| `ROLLBACK` | 6 | 0.003 | 0 | 0 | 0 | 0.0012 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.2500 | 측정 도구(reset) |
| `SET application_name = $1` | 1 | 0.000 | 0 | 0 | 0 | 0.0187 | **요청 외(예약 작업 등)** |

#### profile_password (측정 대상 요청 2010건, 보조 요청 2010건, pgss 5행)

| 쿼리(앞 120자) | calls | 요청 1건당 | 블록 hit+read | read | wal_bytes | mean_exec_time(ms) | 표시 |
|---|---:|---:|---:|---:|---:|---:|---|
| `update accounts set email=$1,nickname=$2,password=$3,provider=$4,provider_id=$5,status=$6,updated_at=$7,username=$8,vers` | 4020 | 2.000 | 24289 | 0 | 1006445 | 0.0279 |  |
| `select a1_0.id,a1_0.created_at,a1_0.email,a1_0.nickname,a1_0.password,a1_0.provider,a1_0.provider_id,r1_0.account_id,r1_` | 4020 | 2.000 | 24172 | 0 | 18446 | 0.0110 |  |
| `BEGIN` | 4020 | 2.000 | 0 | 0 | 0 | 0.0002 |  |
| `COMMIT` | 2 | 0.001 | 0 | 0 | 0 | 0.0003 |  |
| `select 'reset_at', now(), pg_stat_statements_reset()` | 1 | 0.000 | 0 | 0 | 0 | 0.1098 | 측정 도구(reset) |
