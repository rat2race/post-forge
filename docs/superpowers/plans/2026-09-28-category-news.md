# 카테고리 자동 뉴스 게시 구현 계획

**목표:** 10분마다 소량 검색하고, 동일 URL만 중복 제거한 뒤 모든 새 기사를 작성·분류·게시한다. 사용자가 개별 제품 키워드를 등록하지 않는다.

**승인 범위:** 기존 카테고리 유지, 해당 분야가 없으면 GENERAL. 출시/광고/키워드 일치/일일 게시 한도로 자동 수집 기사를 버리지 않는다. 실패는 영속 상태와 지연 재시도로 남긴다. 개별 글 생성의 RAG는 제거한다. 데일리 과거 비교 RAG는 이번 구현 범위에 포함하지 않는다.

**구현 판단:** 기존 news_publish_jobs가 기사 원문 payload, URL 기반 고유 키, 상태 및 게시글 ID를 보존하므로 별도 기사 테이블 대신 기사별 작업으로 재사용한다. 기사 게시와 벡터 적재는 별도 작업이며 원문과 두 작업을 같은 트랜잭션으로 저장한다. 새 메시지 브로커·의존성은 추가하지 않는다. 기존 수동 출시뉴스 API는 호환 경로로 유지한다.

**작업 위치:** 현재 작업 트리의 미커밋 큐 구현을 기반으로 한다. /tmp/postforge-category-baseline-20260928에 시작 시점 스냅샷을 보관했다. 기존 변경을 되돌리거나 전체 커밋하지 않는다.

## 작업 및 검증

- [x] AI: LaunchNewsPostDraft에 boardCategory 추가(기존 4인자 생성자는 GENERAL). 기존 Gateway를 사용해 JSON title/content/summary/tags/boardCategory 응답 파싱·검증. 빈 필수 값, 미등록 enum, 잘못된 JSON은 실패. 프롬프트 인젝션 방어 유지. 과거 RAG 호출 제거. ai 단위 테스트로 정상 분류·GENERAL·잘못된 응답·RAG 미호출 검증.
- [x] 게시: PostCategory.NEWS 추가, LaunchNewsPostRecorder는 별도 recordNews 경로로 생성 카테고리 사용. 기존 출시 수동 경로 호환 유지. 데일리는 NEWS와 기존 PRODUCT_LAUNCH_NEWS 모두 포함. Flyway V0005는 게시글 enum 체크만 확장. board/ingest 테스트 갱신.
- [x] 수집/영속 작업: 스케줄러는 기본 검색어 기술/생활, 검색어당 5건을 최신순으로 검색한다. 설정은 기존 ingest.news.launch 아래 queries/display-count 사용. LaunchNewsCandidate.from의 URL 정규화를 기존 수동 코드와 공유한다. NEWS_ARTICLE/NEWS_EMBEDDING 작업은 URL SHA-256 기반 키로 같은 트랜잭션에 저장한다. 기사별 원본 snapshot 보존. 다른 검색어/수정 요약으로 재수집해도 기존 원본 작업을 반환한다.
- [x] 처리: 기존 단일 NewsJobWorker에 두 작업 종류 추가. 게시 처리에는 출시/광고/일일 한도 gate 없이 생성 결과를 recordNews로 저장한다. 글 저장 및 작업 checkpoint는 같은 트랜잭션이다. 재시작 시 checkpoint가 있으면 중복 생성하지 않는다. 새 종류의 실패·중단은 10분 후 재시도하며, 기존 수동 작업 실패 정책은 유지한다. 임베딩 실패는 게시와 독립적으로 재시도한다. Flyway V0006은 job 종류·next_attempt_at 확장.
- [x] 통합 테스트: 실제 H2 작업 저장과 가짜 외부 클라이언트로 중복 URL, 일반 기사/광고 표현 통과, 3건 초과 게시, 카테고리 저장, 실패 지연 재시도, 재시작, vector 장애 독립성 및 게시 checkpoint 원자성을 검증한다.
- [x] 문서: 자동 수집 설정, 게시 카테고리, 원문 보관 위치, 재시도 및 단일 worker 한계를 기록한다.
- [x] 최종 검증: 관련 모듈 테스트 → 전체 check → git diff --check 및 독립 코드 리뷰. 실 서비스 API 호출·자동 게시·배포는 실행하지 않는다.

## 검증 기록

- 독립 코드 리뷰: 수정 시점 스냅샷 대비 수집·중복·재시도·게시 원자성·마이그레이션·호환성 검토, 지적 사항 없음.
- 새 통합 검사: 5개 검색 결과 중 동일 URL 1건 제외 → NEWS 4건 게시, 생성 카테고리 저장, RAG 미호출. 잘못된 카테고리/임베딩 실패 후 독립 재처리. 게시 checkpoint 롤백 및 재시작 시 재생성 방지.
- 작업 큐 검사: 동시 수집 2회에도 URL당 2개 작업만 저장, 원본 snapshot 유지, 10분 이후 재시도.
- 실제 PostgreSQL: 별도 임시 DB에서 V0000~V0006 적용 및 NEWS/NEWS_ARTICLE/NEWS_EMBEDDING 저장 확인 후 테스트 DB 삭제. 기존 앱 DB 변경 없음.
- 외부 Naver/LLM 실호출 및 운영 게시/배포는 실행하지 않음. 실서버 smoke 테스트는 환경 조건으로 skip.
