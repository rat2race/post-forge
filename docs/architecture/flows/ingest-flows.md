# Ingest API 흐름

Endpoint 명세는 [통합 API 명세의 Ingest](../../api/README.md#ingest)가 canonical이다.

경계 원리: `ingest`는 orchestration만 소유한다. 외부 API client는 `source`, 게시글 쓰기는 `core`의 `PostWriter` port(구현은 `board`), 벡터 저장은 Spring AI `VectorStore` API(bean은 `ai`가 생성)로 위임한다. `ingest`는 `ai`/`board` 구현 모듈을 직접 의존하지 않는다.

## POST /api/ingest/documents — 문서 적재

공용 `vector_store`에 쓰며 account별 소유권·검색 격리가 없으므로 ADMIN만 호출한다.

1. `IngestDocumentsUseCase.ingest` (`@Transactional`) — `DocumentChunker`가 Spring AI `TokenTextSplitter`로 원본 문서를 token chunk로 나눈다.
2. `DocumentChunkStore.store` — 각 chunk의 embedding을 만들어 `vector_store`에 저장한다.

원리: vector store 저장에 실패하면 원본을 보존하는 fallback이 없으므로 성공으로 접수하지 않고 `503 DOCUMENT_STORE_UNAVAILABLE`을 반환한다.

## 뉴스 문서 수집 (POST /api/admin/news-documents/manual)

1. keyword + topics를 조합해 검색 query들을 만든다.
2. `source`의 Naver News adapter로 검색하고 link 기준으로 중복 제거한다.
3. 뉴스 내용을 공용 경계 모델인 `SourceDocumentCommand`로 변환해 위의 문서 적재 파이프라인으로 보낸다(RAG 검색용).

## 출시 뉴스 자동 게시 (POST /api/admin/launch-news/manual + 스케줄)

`PublishLaunchNewsUseCase.publish`(트랜잭션 없음)의 후보별 gate 순서:

1. **후보 수집**: keyword × topics(기본: 신제품/출시/공개/사전예약) query로 Naver News 검색, canonical URL로 정규화(scheme/host 소문자화, query/fragment 제거).
2. **중복 gate**: 같은 실행 내 중복 + `post_reference_links.canonical_url` 존재 여부 → `DUPLICATE_ARTICLE`.
3. **콘텐츠 gate**: `LaunchNewsEligibilityPolicy`가 광고성 문구(`ADVERTISING`), 출처 불명(`UNKNOWN_SOURCE`), 필수 출시 키워드 미포함(`MISSING_LAUNCH_KEYWORD`)을 거른다. 순수 함수 정책이라 단위 테스트로 검증된다.
4. **daily cap gate**: keyword+발행일 기준 게시 수가 `dailyCap`을 넘으면 `DAILY_CAP_EXCEEDED`. DB count는 key당 1회만 조회하고 이후는 메모리에서 증가시킨다.
5. **AI 초안**: `core`의 `LaunchNewsPostDraftGenerator` port로 요약/초안 생성. 실패(`Optional.empty`)면 `AI_GENERATION_FAILED` skip — AI 실패가 배치 전체를 중단시키지 않는다.
6. **게시**: `LaunchNewsPostRecorder.record`의 짧은 `@Transactional` 안에서 `PostWriter` port로 `PRODUCT_LAUNCH_NEWS` 게시글 작성(작성자는 system 계정 `accountId=0`, nickname `PostForge News Bot`)과 `post_reference_links` 출처 evidence 저장을 함께 수행한다(링크 없이 글만 남으면 다음 실행에서 중복 발행되므로 같은 트랜잭션이어야 한다). 저장 중 유니크 제약 충돌(`DataIntegrityViolationException`)은 그 기사만 `DUPLICATE_ARTICLE` skip으로 격리한다.
7. 응답은 생성된 postId 목록 + skip 목록(url, reason).

스케줄 실행: `LaunchNewsPublishScheduler`는 `ingest.news.launch.scheduler.enabled=true`일 때만 활성화되고, `tracked_keywords`의 활성 row를 순회하며 `SYSTEM_BATCH` origin으로 실행한다. `tracked_keywords.category`는 생성 게시글의 `board_category`로 전달된다. 키워드 등록 API는 없고 DB에 직접 넣는다. manual endpoint는 admin 전용이다.

원리: "수집된 모든 item → AI → 공개 게시"를 금지하고, deterministic gate를 **AI 호출 앞에** 배치해 LLM 비용을 통과 후보에만 쓴다. 게시된 글에는 반드시 출처 evidence(reference link)가 남아 daily cap과 중복 판정의 기준이 된다. 정책: [AI Cost Policy](../../policy/ai-cost-policy.md)

트랜잭션 경계: 뉴스 검색과 LLM 초안 생성은 트랜잭션 밖에서 실행되고(읽기 gate들은 각자 짧게 커넥션을 쓰고 반납), 기사 1건 저장(post + reference link)만 `LaunchNewsPostRecorder`의 짧은 트랜잭션이다. 한 기사의 저장 실패는 해당 기사 skip으로 격리되며 이전 기사들의 저장을 롤백하지 않는다.

## 데일리 요약 게시 (POST /api/admin/news/digest + 스케줄)

`DailyDigestScheduler`(`ingest.news.digest.scheduler.enabled=true`일 때만 bean 생성)가 기본 매일 06:00(`ingest.news.digest.cron`)에 어제 날짜로 `PublishDailyDigestUseCase.publish`를 호출한다. 수동 endpoint는 admin 전용이며 `newsDate` 생략 시 어제다.

`PublishDailyDigestUseCase.publish`(트랜잭션 없음)는 `BoardCategory` 전 분야를 순회하며 분야별로:

1. **소스 조회**: `core`의 `DailyDigestSourceReader` port(구현은 `board`)로 해당 날짜에 게시된 `PRODUCT_LAUNCH_NEWS` 게시글의 title/summary를 읽는다. 없으면 `NO_SOURCE` skip.
2. **멱등 gate**: 제목이 `[분야] 데일리 브리핑 - {날짜}`로 결정적이므로, 같은 분야+제목의 `DAILY_DIGEST` 게시글 존재 여부로 재실행을 걸러낸다 → `ALREADY_PUBLISHED`.
3. **LLM 생성**: `core`의 `DailyDigestDraftGenerator` port로 요약 초안 생성 — 트랜잭션 밖. 실패(`Optional.empty`)는 `AI_GENERATION_FAILED` skip으로 격리되어 다른 분야를 중단시키지 않는다.
4. **게시**: `PostWriter` port로 `DAILY_DIGEST` 게시글 작성(system 계정 `accountId=0`, `SYSTEM_BATCH` origin). 별도 테이블 없이 `posts`를 재사용한다.

원리: 출시뉴스 게시글이 이미 gate를 통과한 소스이므로 추가 콘텐츠 gate 없이 멱등 체크만 두고, LLM 비용은 소스가 있고 아직 게시되지 않은 분야에만 쓴다.
