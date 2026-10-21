# 요청 흐름

PostForge는 사용자가 올린 자료로 학습하는 서비스다. 학습 흐름은 [Study](#study)에 있다. 뉴스 수집·자동 게시·데일리 종합은 [ADR-008](../decisions/adr-008-switch-to-learning-platform.md)에 따라 지웠다. 게시판은 [ADR-009](../decisions/adr-009-simplify-learning-flow.md)에 따라 지웠다.

Endpoint, DTO, status의 정본은 [API 문서](../api/README.md)다. 이 문서는 모듈 경계, 실패 처리, 일관성 보장만 설명한다.

## 공통 구조 원리

```text
presentation -> application -> domain
                         -> port <- infrastructure
```

- application service가 트랜잭션 경계를 소유하고, LLM 호출은 긴 DB 트랜잭션 밖에서 실행한다.
- OSIV(`spring.jpa.open-in-view`)는 끈다. 영속성 컨텍스트와 DB 커넥션은 서비스 트랜잭션이 끝나면 닫힌다. 응답 DTO는 트랜잭션 안에서 지연 컬렉션까지 복사해 만든다. 읽기 API 전체를 `ReadEndpointSmokeTest`가 OSIV 없이 호출한다.
- 모듈 간 구현 결합이 필요한 경계는 `core` port로 분리한다. 허용 의존성은 [Module Dependency Policy](./module-dependencies.md)를 따른다.
- 인증과 소유권은 `accountId`를 기준으로 판단한다. 세부 경계는 [Authentication Architecture](./authentication.md)를 따른다.
- Redis에는 인증 보호와 token처럼 복구 가능한 보조 상태만 둔다.
- 목록·상세·풀기는 LLM을 호출하지 않는다. 비용이 드는 호출은 사용자 요청 또는 admin/system 흐름에서만 수행한다([AI Cost Policy](../policy.md#ai-cost)).

## AI

LLM은 `core`의 `StudyAssistant` port 뒤에서 실행하며 provider와 model은 실행 설정으로 선택한다. 호출 지점은 학습 문제 초안뿐이다.

LLM adapter는 장애 시 null을 반환하고 metric을 남긴다. 학습 쪽은 이를 빈 초안 목록으로 받아 문제 0개로 끝내고, 응답이 없었다고 알린다. LLM 출력은 문제 초안으로만 쓰고, 근거 문장이 자료에 그대로 있어야 저장한다([Study](#study)).

## Auth

인증은 Spring Security와 JWT를 사용하며 Redis가 이메일 인증, 로그인 시도 제한, refresh token, OAuth2 일회성 교환 코드를 보관한다. endpoint별 요청 형식은 [API 문서](../api/README.md), token/cookie와 오류 경계는 [Authentication Architecture](./authentication.md)를 따른다.

- 이메일 발송 제한은 Redis Lua script로 cooldown·rate·lock을 원자적으로 평가하며 장애 시 fail-closed다. 인증 token과 OAuth2 교환 code는 `getAndDelete`로 한 번만 소비한다.
- 로그인은 BCrypt 비교 전에 저비용 Redis guard를 통과해야 한다. 성공하면 실패 기록을 지우고 access/refresh token을 발급한다.
- 재발급은 Redis 저장 refresh token과 요청 token을 상수 시간 비교한 뒤 새 refresh token으로 rotation한다. 동시성 한계는 [ADR-002](../decisions/adr-002-refresh-token-rotation.md)에 기록한다.
- 비밀번호 변경과 로그아웃은 저장된 refresh token을 폐기한다. 이미 발급된 stateless access token은 만료까지 유효하다.

Redis key 소유권은 [DB Schema Ownership](../database/schema-ownership.md#non-relational-storage)을 따른다.

## Study

`study`는 사용자가 올린 자료로 문제를 만드는 흐름을 소유한다. LLM은 `core`의 `StudyAssistant` port 뒤에 있고 `ai`가 구현한다. 원칙은 [ADR-008](../decisions/adr-008-switch-to-learning-platform.md)·[ADR-009](../decisions/adr-009-simplify-learning-flow.md), endpoint와 규칙은 [API 문서](../api/README.md#study)를 따른다.

```text
파일 업로드 -> 하루 상한 -> 형식 판별 -> (TXT·MD) 이 JVM에서 읽기
                                     -> (PDF·HWP·HWPX) 변환 프로세스(별도 JVM, 256MB·30초) -> 글자 + 놓친 것
자료 업로드(커밋) -> 메모리 실행기: LLM 문제·정답·근거 초안 -> 남기는 조건 검사 -> 문제 저장 + READY
                                    (초안 없음·전부 버림) -> 문제 0개 + 이유
풀기: 답 -> 정답 용어 비교(AnswerMatcher) -> 맞힘(solved) / 틀림(wrong_count+1)   (LLM 없음)
```

- LLM에 보낼 글자는 study의 `ExcerptPicker`가 고른다. 4000자 이하면 그대로, 길면 문서 전체에서 8구간을 떼어 잇는다. 교재 앞부분(목차·머리말)만 보내지 않기 위해서다. ai 모듈은 받은 글자를 그대로 보낸다.
- LLM 호출은 트랜잭션 밖에서 하고 결과 저장만 짧은 트랜잭션으로 묶는다.
- LLM 출력은 문제·정답 용어·근거 초안으로만 쓴다. 근거가 자료에, 정답이 근거에 그대로 있어야 저장한다(`QuestionDraftRules`). 문제에 정답이 보이면 근거 문장에서 정답 자리를 비운 빈칸 문제로 바꿔 저장한다. 다른 문제로 대신 채우지 않는다.
- 문제 생성은 자료 저장을 커밋한 뒤 메모리 실행기에서 돈다.
  - 재시작으로 잃은 생성은 기동 직후(`ApplicationReadyEvent`) `GENERATING` 자료를 다시 맡겨 잇는다.
  - 원래 작업과 복구가 겹쳐도 `StudySource`의 `@Version`과 상태 검사 덕분에 저장은 한 번만 된다.
  - 종료 중 끊긴 생성은 저장하지 않아 `GENERATING`으로 남고, 다음 기동에 다시 맡는다. 실행기가 이미 닫혀 맡기지 못한 업로드도 성공으로 끝나고 같은 길을 간다.
  - LLM 호출은 한 번에 하나다. 동시에 보내면 LLM 서버 앞에서 기다린 시간까지 요청 제한 시간(기본 60초)에 들어가 뒤 생성이 빈 응답으로 끝난다.
  - 인스턴스 하나를 전제한다. 여럿이면 DB 작업 큐로 옮긴다.
- 파일 변환을 별도 JVM으로 나눈 이유: PDFBox의 메모리 설정은 스트림 디코딩에 걸리지 않고, hwplib은 깨진 레코드에서 끝나지 않을 수 있다. 같은 JVM 안에서는 압축 폭탄과 무한 루프를 멈출 수 없다. 변환 프로세스는 힙 256MB와 30초로 묶고, 외부 DTD·엔티티 접근을 끄고, 앱 환경변수(DB·JWT 비밀값)를 넘기지 않는다. 변환은 서버 전체에서 한 번에 하나다(인스턴스 하나 전제). 60만 자를 넘는 글자는 변환 프로세스가 `TEXT_TOO_LONG`으로 돌려줘 앱 JVM 메모리에 올라오지 않는다. 앱은 결과 파일을 8MB까지만 읽고, 텍스트 파일은 풀기 전에 바이트 수로 상한을 본다.
- 풀기는 `StudyPracticeService`가 맡는다. 이 서비스는 `StudyAssistant`를 갖지 않아 LLM을 부를 수 없다. 같은 문제의 동시 제출은 `StudyQuestion`의 `@Version`으로 한 번만 반영하고, 이미 맞힌 문제는 `409 ALREADY_SOLVED`로 거절한다.
- 히스토리 목록은 문서별 문제 수·못 맞힌 수·틀린 적 있는 수를 그룹 쿼리 한 번으로 센다. 목록은 본문을 읽지 않고 `id`·제목·상태·올린 시각 네 열만 가져온다. 문서를 지우면 `study_questions`의 외래 키 CASCADE가 문제를 지운다.
