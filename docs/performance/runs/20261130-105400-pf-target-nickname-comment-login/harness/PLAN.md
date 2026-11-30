# deep3 측정 계획 (2026-11-30)

세 가지 수정의 변경 전후 비교. 버전 배포는 Mac이 요청 전에 끝내 둔다(이 VM은 배포하지 않는다). 요청 하나 = 라벨 하나 = 한 버전의 한 반복이다.

| 라벨 | 떠 있어야 할 버전 | 시나리오 (이 순서) |
|---|---|---|
| `DRY-B0` (`DRY=1`) | B0 | post_create race comment_0 comment_1k comment_10k delete_10k login_attack login_latency |
| `B0-r1`, `B0-r2` | B0 | post_create race |
| `B1-r1`, `B1-r2` | B1 | post_create race comment_0 comment_1k comment_10k delete_10k |
| `B2-r1`, `B2-r2` | B2 | comment_0 comment_1k comment_10k delete_10k login_attack login_latency |
| `B3-r1`, `B3-r2` | B3 | login_attack login_latency |

반복 순서는 B0-r1 → B1-r1 → B2-r1 → B3-r1 → B0-r2 → … 로 번갈아 돈다.

## 시나리오 (양은 고정. 늘리거나 줄이지 않는다)

데이터: 시나리오마다 `seed.sql`(계정 2,000, 글 1,000, 댓글 0) → comment_1k·comment_10k·delete_10k는 `comments.sql`(1~200번 글에 1만 개, 201~400번 글에 1천 개, 합 2,200,000) → Redis flushall → VACUUM ANALYZE → CHECKPOINT → 건수 확인 → 30초 대기.

| 시나리오 | API | 부하 | 시간 | 워밍업 |
|---|---|---|---|---|
| post_create | `POST /api/posts` (계정 1~600) | constant-arrival-rate 15/s | 134초 | 20초 |
| comment_0 | `POST /api/posts/{401~1000}/comments` (댓글 0개인 글) | 15/s | 134초 | 20초 |
| comment_1k | `POST /api/posts/{201~400}/comments` (댓글 1천 개인 글) | 15/s | 134초 | 20초 |
| comment_10k | `POST /api/posts/{1~200}/comments` (댓글 1만 개인 글) | 15/s | 134초 | 20초 |
| delete_10k | `DELETE /api/posts/{1~200}` (댓글 1만 개인 글). 글마다 작성자 로그인(보조 요청 `api:aux`) 뒤 삭제 | VU 1명이 차례로 200번 | 끝날 때까지(최대 60분) | 391~400번 글 10번 삭제 |
| race | 계정 1001~2000이 한 번씩, 동시에 7개 묶음: 글 3·댓글 3(401~1000번 글)·닉네임 변경 1(`PATCH /api/user/account/nickname`, 새 값 `r<계정번호>n`) | VU 10명 × 100번 = 1,000묶음, 7,000요청 | 끝날 때까지 | 없음 |
| login_attack | `POST /api/auth/login`. 피해 계정 60개(A 1801~1820: 공격 IP 1개×5번, B 1821~1840: IP 3개×4번, C 1841~1860: IP 4개×5번, 틀린 비밀번호). 30초 뒤부터(공격이 끝난 뒤) 피해자가 다른 IP에서 맞는 비밀번호로 10초 간격 12번 | 공격 VU 60, 피해자 VU 60 | 약 2분 30초 | 없음 |
| login_latency | `POST /api/auth/login` (맞는 비밀번호, 요청마다 다른 IP) | 15/s | 134초 | 20초 |

- arrival-rate 시나리오는 preAllocatedVUs 20, maxVUs 100, 요청 타임아웃 10초(delete 300초, race 30초).
- `X-Forwarded-For`는 VU·계정마다 다른 `10.x.y.z`를 넣는다(로그인 제한을 나누려고).
- race는 끝난 뒤 `race-check.sql`로 계정 1001~2000의 글·댓글 닉네임을 계정 닉네임과 대조한다. login_attack은 끝난 뒤 `auth:login:*` 키와 값·TTL을 남긴다.

## 실행

```bash
setsid nohup ~/runs/20261130-deep3-harness/run.sh <라벨> <시나리오...> > ~/runs/deep3-<라벨>.out 2>&1 < /dev/null &
```

- `DRY-B0`만 앞에 `DRY=1`을 붙인다(양을 줄여 스크립트만 검증: 측정 10초, race 20묶음, delete 3번, 피해자 3명).
- `run.sh`가 `~/runs/YYYYMMDD-HHMM-deep3-<라벨>/`을 만들고 스크립트·`sha256.txt`를 복사한다. 끝나면 `analyze.py`가 `result.md`를 쓰고 `progress.log` 마지막 줄이 `ALL DONE`이 된다. 9분 이하 간격으로 `progress.log`를 확인하며 기다린다.
- 끝나면 `result.md` 맨 위에 다음을 덧붙인다: 회차 폴더 이름, `sha256.txt`가 `~/runs/20261130-deep3-harness/SHA256SUMS`와 같은지, `containers-start.txt`의 app 이미지 ID와 시나리오마다 같은지, problems.log 요약.
- 스크립트·조건을 고쳐 다시 돌리지 않는다. 실패도 그대로 둔다.
- Mac 스왑은 Mac 쪽 Claude가 요청 전후로 기록한다.

## 답

회차 폴더 이름, app 이미지 ID, 이상 징후만 짧게.
