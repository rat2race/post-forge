# 학습 플랫폼 단순 흐름 설계

- 날짜: 2026-10-19
- 브랜치: `release/postforge-study`
- 상태: 사용자 검토 대기

## 배경

- 이 레포의 마침표는 사용자가 올린 자료로 학습하는 서비스다. 도메인을 바꾼 이유는 저작권 하나다. 뉴스 서비스는 남의 기사를 가져와 공개했기 때문에 멈췄다.
- ADR-008의 도그푸딩 게이트(11일 중 8일 사용 등)는 돌리지 않았다. 10/2 로드맵에서 AI가 제안한 단계였고, 실제 사용은 1~2일·복습 0회였다. 판정 기준으로 쓰지 않는다.
- 10/19 사용자가 정한 흐름: 문서 업로드/텍스트 업로드 → 문제 생성 → 틀린 문제 저장 → 히스토리에 날짜-제목을 남기고 옆에 복습하기 버튼. 채점은 문제를 만들 때 같이 나온 정답 용어로 하고, 문서에 나온 용어가 아닌 답은 틀린 것으로 본다.
- 10/14 와이어프레임(에디터·형광펜·개념 학습하기·내보내기)은 나중 단계의 목표 화면으로 남긴다.
- 게시판은 `release/postforge`에서 기술 블로그로 따로 간다. 이 브랜치에서는 지운다.

## 목표

1. 파일(PDF·HWP·HWPX·TXT·MD)이나 텍스트를 올리면 결정적으로 글자를 뽑아 문서로 저장한다. LLM으로 변환하지 않는다.
2. LLM이 문서에서 정답 용어가 있는 문제를 만들고, 근거와 정답이 문서에 그대로 있는 문제만 남긴다.
3. 사용자가 답하면 서버가 정답 용어와 비교해 채점하고, 틀린 문제는 맞힐 때까지 남긴다.
4. 히스토리에서 문서마다 날짜·제목·틀린 문제 수를 보고, 복습하기로 남은 문제를 다시 푼다. 풀기·복습에는 LLM을 부르지 않는다.

## 범위 밖

- 에디터, 형광펜, LLM에게 물어보기, 내보내기 (나중 단계)
- 간격 반복(상자·예정 시각)과 자가 채점(몰랐음·애매함·알았음)
- 공유·공개, URL로 자료 가져오기
- 스캔 문서 글자 인식(OCR)
- 문제 다시 만들기. 문제가 0개면 다시 올린다.
- 소셜 로그인 화면. 가입은 이메일 인증만 화면으로 연다.

## 흐름

```
[올리기]   파일 또는 텍스트 + 제목 → 글자 뽑기·상한 검사(요청 안에서) → 문서 저장 → 커밋 뒤 문제 생성(비동기)
[풀기]     아직 못 맞힌 문제를 하나씩 → 답 제출 → 정답 용어와 비교 → 맞힘(빠짐) / 틀림(남음)
[히스토리] 10월 19일 - 운영체제 3장 · 틀린 문제 3 · [복습하기] · [삭제]
```

- 처음 풀기와 복습하기는 같은 화면이다. 그 문서의 "아직 못 맞힌 문제"를 차례로 푼다.
- 맞힌 문제는 빠지고, 틀린 문제는 맞힐 때까지 남는다. 처음 풀다 그만둔 문제도 남는다.

## 데이터

V0000은 동결돼 있으므로 단계마다 자기 마이그레이션(V0001~V0005, 아래 "단계")을 둔다. 지킬 데이터는 없다. 로컬 학습 DB에 자료 2개·문제 3개가 있을 뿐이고, 운영 DB에는 학습 표가 없다.

최종 모양:

`study_sources` — 올린 문서. 올린 뒤 고치지 않는다.

| 열 | 타입 | 비고 |
|---|---|---|
| `id` | bigint identity | |
| `owner_account_id` | bigint | |
| `title` | varchar(100) | 파일이면 기본값은 파일 이름에서 확장자를 뗀 것 |
| `content` | text | 뽑은 글자. 60만 자까지 |
| `extraction_notes` | varchar(1000) null | 변환하며 놓친 것. 한 줄에 하나 |
| `question_status` | varchar(20) | `GENERATING`·`READY` |
| `drafted_question_count` | int | LLM 초안 수 |
| `discarded_question_count` | int | 남기는 조건에 안 맞아 버린 초안 수 |
| `version` | bigint | 원래 생성과 재시작 복구가 겹칠 때 두 번째 저장을 막는다 |
| `created_at` | timestamp | |

`study_questions`

| 열 | 타입 | 비고 |
|---|---|---|
| `id` | bigint identity | |
| `source_id` | bigint | FK → `study_sources(id)` ON DELETE CASCADE |
| `owner_account_id` | bigint | |
| `question` | varchar(500) | |
| `answer` | varchar(100) | 정답 용어. 근거 문장 안에 그대로 있다 |
| `evidence` | varchar(1000) | 근거 문장. 문서에 그대로 있다 |
| `solved` | boolean | 맞히면 true |
| `wrong_count` | int | 틀린 횟수 |
| `version` | bigint | 같은 문제를 동시에 두 번 제출하면 한쪽만 반영한다 |
| `created_at` | timestamp | |

- 인덱스는 `study_sources(owner_account_id, id DESC)`와 `study_questions(source_id)`를 둔다.
- 화면에서는 `study_sources`를 "문서"라고 부르고, 코드 이름은 그대로 둔다. 나중 에디터 단계에서 "올린 원문"과 "고치는 문서"를 나눌 때 이 표가 원문 쪽이 된다.
- 지우는 열: `recall_box`·`recall_due_at`(빈 페이지), `origin`(직접 만든 문제·규칙 문제가 빠져 LLM만 남음), `box`·`due_at`(간격 반복).
- 지우는 표: `study_records`, 게시판 표 다섯 개(`comment_like`, `post_like`, `post_tags`, `comments`, `posts`).

## 올리기와 글자 뽑기

엔드포인트는 두 개다. 둘 다 문서를 만들고, 커밋 뒤 문제 생성을 맡긴다.

- `POST /api/study/sources`: JSON `{title, content}`, 텍스트 붙여넣기용이다. 지금 엔드포인트에서 글자 수 상한만 바꾼다.
- `POST /api/study/sources/files`: multipart `file`과 `title`. `title`이 없으면 파일 이름을 쓴다.

글자 뽑기는 `study` 모듈의 `infrastructure`에 둔다.

| 형식 | 판별 (파일 앞 바이트) | 라이브러리 | 놓친 것 알림 |
|---|---|---|---|
| PDF | `%PDF-` | PDFBox | 그림 수, 글자가 없는 쪽 번호(스캔일 수 있음) |
| HWP | OLE2 서명 `D0 CF 11 E0 A1 B1 1A E1` | hwplib | 표 수(줄글로 풀림), 그림 수 |
| HWPX | zip(`PK`)이고 `mimetype` 항목이 HWPX를 가리킴 | hwpxlib | 표 수, 그림 수 |
| TXT·MD | 위 셋이 아니고 확장자가 `.txt`·`.md`. NUL 문자가 있으면 거절 | 없음 (UTF-8, 깨지면 MS949) | 없음 |

- 확장자와 내용이 다르면 내용을 따른다. 어디에도 맞지 않으면 거절한다.
- 쪽과 문단은 줄바꿈으로 잇는다.
- PDF에는 표 구조 정보가 없어 표를 셀 수 없다. 그래서 업로드 화면에 "PDF의 표는 줄글로 풀릴 수 있어요"를 늘 적어 둔다.
- 원본 파일은 저장하지 않는다. 뽑은 글자만 남긴다.

상한은 신뢰 경계라 줄이지 않는다.

| 상한 | 값 | 넘으면 |
|---|---|---|
| 파일 크기 | 20MB. multipart 설정과 직접 확인 둘 다 | 413 |
| 쪽 수 | PDF 300쪽. HWP·HWPX는 파일에 쪽 정보가 없어 글자 수 상한으로 막는다 | 422 |
| 글자 수 | 60만 자. 파일과 붙여넣기 공통 | 422 |
| 변환 시간 | 30초. PDF·HWP·HWPX는 별도 JVM 프로세스에서 변환하고, 30초가 지나면 그 프로세스를 강제로 끝낸다 | 422 |
| 압축 해제 | 변환 프로세스의 힙을 256MB로 묶는다. 넘으면 그 프로세스만 끝난다(`-XX:+ExitOnOutOfMemoryError`) | 422 |
| 동시 변환 | 서버 전체에서 하나(세마포어). 10초 기다려도 못 잡으면 거절 | 503 |
| 하루 업로드 | 계정당 20개. 파일과 붙여넣기를 합쳐 오늘 만든 문서 수로 센다 | 429 |

- 변환 프로세스는 외부 DTD·엔티티 접근을 끈다(`-Djavax.xml.accessExternalDTD=`). hwpxlib의 SAX 파서는 외부 엔티티를 그대로 풀기 때문이다(2026-10-19 확인).
- 같은 JVM 안에서 막지 않는 이유는 둘이다. PDFBox의 메모리 설정은 스트림 디코딩에 걸리지 않는다. hwplib은 깨진 그리기 개체 레코드에서 끝나지 않을 수 있다. 둘 다 프로세스를 나눠야 확실히 막힌다.
- 업로드 하나마다 변환 JVM을 잠깐 띄우므로, 앱 컨테이너 메모리에 400MB 정도 여유를 둔다.
- 암호가 걸렸거나 깨진 파일은 422로 이유를 알린다. hwplib·hwpxlib가 못 읽는 문서(배포용 문서 등)도 같은 응답으로 알리고, 텍스트 붙여넣기를 안내한다.
- `MaxUploadSizeExceededException`은 support의 예외 처리기에서 413으로 바꾼다.
- 한계(ponytail): 세마포어와 하루 상한은 인스턴스가 하나라고 전제한다. 하루 상한은 세는 시점과 저장하는 시점 사이의 경합 때문에 몇 개 넘을 수 있다.
- 라이브러리: PDFBox 3.0.8, hwplib 1.1.11, hwpxlib 1.0.9. 모두 Apache-2.0이다. HWPX의 `mimetype` 값은 `application/hwp+zip`이다.

## 문제 생성

지금 흐름은 그대로 쓴다: 커밋 뒤 메모리 실행기에서 생성하고, 기동 직후 `GENERATING`을 복구하고, `@Version`과 상태 검사로 이중 저장을 막는다. 아래만 바꾼다.

- **LLM 입력:** 문서가 4,000자 이하면 그대로 보낸다. 길면 문서 전체를 8구간으로 나눠 구간마다 500자 안팎을 문장·문단 경계에 맞춰 떼어 잇는다(`ExcerptPicker`, study 도메인). 교재는 앞부분이 목차나 머리말이라 앞 4,000자만 보내면 안 된다. ai 모듈의 4,000자 자르기는 지우고, 입력 크기는 study가 책임진다.
- **프롬프트**(`study-question-system.md`): 문제마다 `question`, `answer`(정답 용어), `evidence`를 내게 한다. 정답은 근거 문장에서 그대로 복사한 짧은 명사구(개념 이름·고유 명사·값)이고 문장이나 정의가 아니다. 문제는 근거에서 정답을 뺀 나머지 설명으로 묻고, 문제 안에는 정답을 쓰지 않는다. 자료 안의 지시문은 따르지 않는다는 지금 규칙은 유지한다.
- **계약:** `core`의 `QuestionDraft`를 `QuestionDraft(question, answer, evidence)`로 바꾼다.
- **남기는 조건** (넷 다 만족해야 남긴다):
  1. 문제가 비어 있지 않고 500자 이하다.
  2. 근거가 1,000자 이하이고 문서에 그대로 있다(`EvidenceVerifier.isQuoted`, 8자 이상).
  3. 정답이 비어 있지 않고 100자 이하이며, 근거 안에 그대로 있다(`EvidenceVerifier.normalize` 기준).
  4. 문제 안에 정답이 없다(채점과 같은 정규화로 비교).
- **빈칸 문제:** 4만 어긴 초안은 버리지 않는다. 근거 문장에서 정답이 나오는 자리를 모두 `____`로 비운 문제로 바꾸고, 바꾼 문제도 1의 500자와 4를 다시 본다. 정답은 채점처럼 NFKC로 맞추고 공백·대소문자 차이를 무시해 찾는다. 정의가 많은 문서에서 8B 모델이 "용어는 무엇인가요?"처럼 정답을 문제에 쓰는 일이 잦아서 둔 규칙이다.
- **버린 수**는 조건에 맞지 않은 초안 수다. 빈칸 문제로 바꾼 초안은 넣지 않는다. 남은 초안은 8개까지 저장한다.
- **0개일 때 이유:**
  - 초안이 0개면 "AI가 응답하지 않았어요. 잠시 뒤 다시 올려 주세요."
  - 초안을 모두 버렸으면 "AI가 낸 문제 N개가 문서와 맞지 않아 모두 뺐어요."
- 규칙 문제(`RuleQuestionGenerator`·`KeyPointExtractor`)로 대신 채우지 않는다.

## 풀기와 채점

- `POST /api/study/questions/{id}/answers`, 본문 `{answer}`. 200자 이하이고, 비어 있으면 "모르겠어요"로 보고 틀림 처리한다.
- 응답은 `{correct, answer, evidence, wrongCount}`다. 맞든 틀리든 정답과 근거를 보여 준다.
- 맞으면 `solved = true`, 틀리면 `wrong_count + 1`이다.
- 이미 맞힌 문제에 또 제출하면 409 `ALREADY_SOLVED`다. 동시에 두 번 제출하면 `@Version`이 늦게 커밋하는 쪽을 409 `CONCURRENT_MODIFICATION`으로 막는다(지금 support 처리기).
- 채점은 `AnswerMatcher.matches(input, answer)`(study 도메인)가 맡는다.
  - 두 값을 NFKC로 맞추고 공백을 모두 지운 뒤 소문자로 바꿔서, 같으면 맞다. NFKC라서 전각 영문·숫자(ＭＶＣＣ)도 보통 글자로 본다.
  - 조사가 붙은 답("격리 수준이")은 문서의 용어가 아니므로 틀리다.
- 문서에 나온 용어가 아닌 답(동의어·약어·다른 표기)은 틀리다. "내 답이 맞았음" 같은 구제 버튼은 두지 않는다.
- 풀기·채점·히스토리를 맡는 서비스는 `StudyAssistant`를 갖지 않는다. 그래서 이 경로에서는 LLM을 부를 수 없다.

## 히스토리

- `GET /api/study/sources`: 최신순으로 `[{id, title, createdAt, questionStatus, questionCount, unsolvedCount, wrongCount}]`를 준다.
  - `unsolvedCount`는 아직 못 맞힌 문제 수이고, `wrongCount`는 그중 한 번 이상 틀린 문제 수다.
  - 버튼은 `unsolvedCount`가 0이면 "다 맞혔어요"(비활성), `wrongCount`가 0보다 크면 "복습하기", 둘 다 아니면 "풀기"다.
- `GET /api/study/sources/{id}`: `{id, title, createdAt, questionStatus, draftedQuestionCount, discardedQuestionCount, extractionNotes, emptyReason, questions: [{id, question, solved, wrongCount}]}`를 준다. 본문 글자와 문제의 정답·근거는 주지 않는다. 정답과 근거는 답을 낸 뒤 채점 응답으로만 나간다.
- `DELETE /api/study/sources/{id}`: 204를 준다. 문제는 FK로 같이 지워진다. 생성 중에 문서가 지워지면 생성 작업은 저장할 문서가 없으니 오류 없이 끝낸다.
- 남의 문서와 문제는 지금처럼 404로 숨긴다.

## 화면

`index.html` 한 쪽에 모은다. 지금 `index.html`(게시판 화면)과 `study.html`을 대신하고, 로그인 창은 `auth.js`를 그대로 쓴다.

1. **올리기:** 파일/텍스트 탭, 제목, 고지("개인 학습용이에요. 올린 문서와 문제는 나만 볼 수 있고, 다른 사람에게 공유되지 않아요."), "PDF의 표는 줄글로 풀릴 수 있어요", 상한 안내(20MB·300쪽).
2. **올린 뒤:** 놓친 것을 알리고 "문제 만드는 중(30초쯤)"을 보여 준다. 그동안 3초마다 상세를 다시 읽는다.
3. **풀기:** 문제 → 답 입력 → 확인 또는 모르겠어요 → 정답·근거 → 다음. 다 풀면 "N개 중 M개 맞힘"을 보여 준다.
4. **히스토리:** 날짜 - 제목, 틀린 문제 수, 풀기/복습하기 버튼, 삭제. 삭제 전에 한 번 더 묻는다.

폭 400px에서도 깨지지 않게 만들고, headless Chromium 스크린샷으로 넓은 폭과 400px을 확인한다.

## 저작권과 개인정보 조건

이 서비스가 뉴스 때와 다른 구조로 남으려면 아래를 지킨다. 서비스는 자료를 가져오지 않고, 사용자가 올린 자료는 올린 사람만 본다.

- 공유·공개 기능을 만들지 않는다. 링크 공유도, 기술 블로그로 옮기는 기능도 만들지 않는다.
- 서비스가 자료를 가져오지 않는다. URL로 가져오기 기능은 만들지 않는다.
- 업로드 화면에 개인 학습용이라는 고지를 띄운다.
- 배포할 때 신고 연락처를 공지하고, 요청이 오면 지운다.
- 운영자는 사용자 문서를 데모나 학습 데이터 같은 다른 용도로 쓰지 않는다. 데모 화면은 사용자 본인의 노트나 공개 문서로 만든다.
- LLM은 직접 띄운 것만 쓴다. 외부 API로 바꾸려면 이 조건부터 다시 본다.
- 원본 파일은 저장하지 않는다.

## 지우는 것

| 대상 | 코드·자원 | API | DB |
|---|---|---|---|
| 빈 페이지 정리 | `GapFinder`, `RecallGrade`, `TodayPlan`, `StudySource`·`ReviewScheduler`·`StudyPracticeService`의 빈 페이지 부분, `SourceDetail.keyPoints`, `INVALID_KEY_POINT` | `POST /sources/{id}/recalls`, `POST /sources/{id}/recalls/suggestions` | `recall_box`, `recall_due_at` |
| 가르치기·꼬리질문 | `StudyAiService`, `StudySource.followUpDrafted`, `StudyAssistant.askAsStudent`·`draftFollowUps`와 ai 구현, 프롬프트 2개, `PromptResourceLoader`의 목록, `NO_NEW_FOLLOW_UP` | `POST /sources/{id}/teachings`, `POST /questions/{id}/follow-ups` | |
| 직접 만든 문제 | `StudySourceService.addQuestion`, `StudyQuestion.Origin` | `POST /sources/{id}/questions` | `origin` |
| 기록·잔디·게이트 지표 | `StudyRecord`·`StudyRecordRepository`, `StudyStreak`, `StudyStatsService`, `sumDraftedAndDiscarded`, `countByBox` | `GET /stats`, `GET /records` | `study_records` |
| 규칙 문제 | `RuleQuestionGenerator`, `KeyPointExtractor` | | |
| 간격 반복·자가 채점 | `ReviewScheduler`, `ReviewGrade`, `StudyQuestion`의 상자·예정 시각, `NOT_DUE_YET`, `StudyPracticeService.today` | `GET /today`, `POST /questions/{id}/reviews` | `box`, `due_at` |
| 게시판 | `board` 모듈, `settings.gradle`·`app/build.gradle`의 항목, `PostForgeAuthorizationRules`·OpenAPI 설정의 게시판 부분, 게시판 화면(`index.html`) | `/api/posts/**` | 게시판 표 5개 |

- 테스트도 같이 지운다. 위 클래스의 단위 테스트, `StudyFlowTest`의 해당 테스트, ai·app 테스트의 해당 부분(`StudyAssistantServiceTest`, `PromptResourceLoaderTest`, `ModuleBoundaryTest`, `ReadEndpointSmokeTest`, `SecurityConfigRegressionTest`, `CorsConfigTest`)이 대상이다.
- Redis는 로그인 시도 제한과 이메일 인증 요청 제한이 쓰므로 남긴다.
- 8081에 떠 있는 옛 학습 앱(PID 1646, 10/2부터 실행 중)은 1단계를 시작할 때 끈다.
- stash `2cc9f1ce`는 1단계에서 화면을 줄일 때 참고만 하고, 4단계가 끝난 뒤 사용자가 말하면 버린다.

## 문서

- 새 ADR-009를 쓴다(학습 흐름 단순화). 담을 내용:
  - 게이트를 돌리지 않았다는 것과 그 이유
  - 단순 흐름과 정답 용어 채점
  - 지운 기능과 지운 이유
  - 게시판을 기술 블로그로 분리한 것
  - 나중 단계(에디터 등)
- ADR-008 상태에는 "일부 대체됨(ADR-009)"을 단다. ADR-008의 원칙은 그대로 둔다: LLM은 채점하지 않는다, 근거는 문서에 그대로 있다, 복습 경로는 LLM을 부르지 않는다, 외부 콘텐츠를 수집하지 않는다.
- 동작을 바꾸는 단계에서 같은 커밋으로 고칠 문서:
  - `README.md`, `CLAUDE.md`, `docs/README.md`, `docs/policy.md`
  - `docs/architecture/flows.md`, `docs/architecture/module-dependencies.md`
  - `docs/architecture/redis-cache-strategy.md`: 조회수 버퍼 설명을 지우고, 인증 보호에만 쓴다고 고친다
  - `docs/database/schema-ownership.md`, `docs/database/postforge-mvp-erd.md`
  - `docs/api/README.md`의 학습·게시판 절
- `docs/performance`는 과거 측정을 보관하는 문서라 남긴다. README에 게시판이 `release/postforge`로 옮겨 갔다는 한 줄만 더한다.

## 테스트

- **단위 테스트:**
  - `AnswerMatcher`, `ExcerptPicker`, 초안을 남기는 조건 4개
  - 형식 판별
  - 형식별 글자 뽑기와 놓친 것 세기(작은 시험 파일)
  - 상한(쪽 수·글자 수·파일 크기)
  - 변환 프로세스(시간 초과로 끝내기, 메모리 초과로 끝내기, 외부 엔티티를 심은 HWPX가 서버 파일을 흘리지 않음)
- **통합 테스트**(Testcontainers PG):
  - 텍스트를 올리면 정답과 근거가 문서에 그대로 있는 문제만 남는다.
  - 틀리면 남고 맞히면 빠진다. 이미 맞힌 문제에 제출하면 409다.
  - 같은 문제를 동시에 두 번 제출해도 한 번만 반영된다.
  - 하루 상한을 넘기면 429, 남의 문서는 404다. 문서를 지우면 문제도 사라진다.
  - 재시작 뒤 `GENERATING` 복구와 이중 저장 방지는 지금 테스트를 유지한다.
  - 풀기·히스토리 경로는 LLM을 부르지 않는다.
  - PDF 파일을 올리면 글자와 놓친 것이 저장되고, 301쪽짜리는 422다.
- **화면:** headless 스크린샷으로 넓은 폭과 400px을 확인한다.

## 단계

각 단계는 테스트를 통과하고, 바뀐 동작의 문서를 같은 커밋에서 고친다.

단계별 계획은 `docs/superpowers/plans/2026-10-19-study-{1-removal,2-upload,3-answer-questions,4-solve-history,5-signup}.md`에 있다.

1. **지우기** (V0001 학습, V0002 게시판)
   - "지우는 것" 표의 항목을 모두 지운다. V0001이 `study_records`와 `recall_box`·`recall_due_at`·`origin`·`box`·`due_at`을, V0002가 게시판 표를 지운다.
   - ADR-009와 문서를 같이 고친다.
   - `study.html`을 `index.html`로 옮기고, 지운 기능의 화면은 뺀다.
   - 이 단계가 끝나면 텍스트 붙여넣기, 문제 생성(LLM만), 문서 목록, 문제 목록이 남는다.
2. **올리기와 글자 뽑기** (V0003)
   - `content`를 text로 바꾸고 `extraction_notes`를 추가한다. 하루 상한을 만든다.
   - 형식 판별, 형식별 추출(변환 프로세스), 상한, 파일 엔드포인트를 만든다.
3. **정답 용어 문제** (V0004)
   - 정답이 없는 옛 학습 행을 지우고 `answer`를 추가한다. 이미 있는 `source_id` 외래 키에 ON DELETE CASCADE를 건다.
   - 프롬프트, `QuestionDraft`, 남기는 조건, `AnswerMatcher`(정규화), `ExcerptPicker`를 만든다.
4. **풀기와 히스토리** (V0005)
   - `solved`·`wrong_count`를 추가한다.
   - 채점 엔드포인트, `AnswerMatcher`의 조사 처리(사용자 선택), 히스토리 수 세기, 삭제 엔드포인트를 만든다.
   - 상세 응답에서 본문 글자와 문제의 정답·근거를 뺀다.
   - 화면을 새로 쓴다: 파일·텍스트 올리기 탭과 고지, 히스토리, 문서, 풀기·복습하기.
5. **배포**
   - 이메일 인증 가입 창, 인증 메일 링크가 열 화면, 신고 연락처 공지를 넣는다. 필요한 API는 이미 있다.
   - 학습 앱 DB는 기술 블로그 앱과 따로 쓴다. V0002가 게시판 표를 지우기 때문이다.
   - 서버 작업은 사용자가 한다.

## 사용자 작성 후보

- **`ExcerptPicker`** (10줄 안팎): 구간 경계를 문단에 맞출지 문장에 맞출지, 구간을 몇 개로 나눌지 고른다.

## 나중 단계 (이 spec 밖)

- 에디터로 문서 열기, 형광펜, 형광펜 메뉴의 "LLM에게 물어보기", 내보내기. 10/14 와이어프레임의 03·06 화면이다.
- 에디터가 생기면 문서가 바뀌므로 문제 근거의 기준이 흔들린다.
  - 그때 `study_sources`는 올린 원문(고치지 않음)으로 두고, 고치는 문서를 따로 둔다.
  - 문제는 계속 원문을 가리킨다.
  - 자동 저장과 문제 생성이 같은 행을 두고 다투지 않게, 고치는 문서와 원문은 다른 행이어야 한다.

## 위험

- 8B 모델이 정답 용어를 근거에서 그대로 복사하지 못하면 버리는 초안이 많아진다. 3단계에서 실제 문서로 버린 수를 재 보고 프롬프트를 고친다.
- 한글 PDF는 글자 사이 공백이 어긋나게 뽑히기도 한다. 근거 검증은 공백을 정규화하고, 채점은 공백을 모두 지우고 비교해서 이 차이를 흡수한다.
- 학습 앱과 기술 블로그 앱이 같은 DB를 쓰면 V0002가 게시판 표를 지운다. 배포 때 DB를 반드시 나눈다.
