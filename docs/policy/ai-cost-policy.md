# AI Cost Policy

> Current: AI chat, internal launch-news AI draft port, public read path AI 호출 금지, deterministic pre-gate, shared `TextGenerationClient` metric/log.

PostForge의 AI 정책은 기능보다 비용 통제를 우선한다. AI는 모든 요청의 기본 동작이 아니라 명시적으로 실행되는 작업이다.

## Current Invariants

- 게시글 목록·상세·댓글 조회는 AI를 호출하지 않는다.
- 사용자 AI 기능은 인증된 사용자가 채팅을 명시적으로 요청할 때만 실행한다.
- 출시 뉴스 AI draft는 [통합 API 명세의 Ingest](../api/README.md#ingest) gate를 통과한 batch/admin/system write flow에서만 실행한다.
- 수집된 모든 item을 AI 호출이나 공개 게시글로 연결하지 않는다.
- 현재 호출은 shared `TextGenerationClient`의 metric/log 대상이다.

## Current AI Boundary

AI를 사용하지 않는 검색과 모델 생성 요청을 구분한다.

- DB/vector 검색, 관련 자료 조회, 출처 링크 추천은 AI 호출이 아니다.
- 채팅 답변과 내부 출시 뉴스 draft 생성은 AI 호출이다.
- 출시 뉴스 생성 결과는 별도의 admin/system gate와 write flow를 통과해야 공개 게시글이 된다.

## Operational Alerts

- 특정 account의 AI 실패율 급증
- system launch-news draft 비용 급증
- source별 API quota 소진
- 조회 API에서 AI usage가 발생하는 이상 징후
