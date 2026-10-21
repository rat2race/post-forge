# PostForge API 명세

현재 `@RestController`, 요청·응답 DTO, `PostForgeAuthorizationRules`, 전역 예외 처리기를 기준으로 한 단일 명세다. Spring Security가 소유하는 `/oauth2/**`, `/login/oauth2/**`와 Swagger/static 경로는 제외한다.

제품은 사용자가 올린 자료로 학습하는 서비스다([ADR-008](../decisions/adr-008-switch-to-learning-platform.md), [ADR-009](../decisions/adr-009-simplify-learning-flow.md)). 학습 API는 [Study](#study), 화면은 `/`, 이메일 인증 링크가 여는 화면은 `/verify-email.html`이다. 뉴스 수집·자동 게시·데일리 종합 API와 게시판 API는 지웠다.

## 공통 계약

### 인증 표기

| 표기 | 호출 조건 |
| --- | --- |
| `PUBLIC` | 인증 없이 호출 가능 |
| `USER` | access token이 필요한 사용자 영역. `ROLE_USER`·`ROLE_ADMIN` 모두 호출할 수 있다. 소유권 조건은 각 엔드포인트 설명에 표기 |
| `ADMIN` | `ROLE_ADMIN` 필요 |

인증이 필요한 요청은 `Authorization: Bearer {accessToken}`을 사용한다. 이 값은 서버가 계정 ID와 역할을 복원해 소유권·권한을 판단하는 데 필요하다.

### 공통 요청 헤더

| 파라미터 | 필요 이유 |
| --- | --- |
| `Content-Type: application/json` | JSON body를 DTO로 역직렬화하고 Bean Validation을 적용하기 위해 필요 |
| `Content-Type: multipart/form-data` | 파일 업로드(`POST /api/study/sources/files`)만 쓴다. 파일과 제목을 한 요청에 담기 위해 필요 |
| `Authorization` | 인증 계정과 역할이 필요한 요청에 사용 |

### Fail

전역·보안 handler가 처리하는 애플리케이션 오류는 다음 형태를 사용한다. `validation`은 Bean Validation 실패일 때만 포함된다. 잘못된 method(`405 METHOD_NOT_ALLOWED`, `Allow` 헤더 포함)와 지원하지 않는 `Content-Type`(`415 UNSUPPORTED_MEDIA_TYPE`)도 같은 형태다. 보안 경로 규칙에 없는 method·경로 조합은 그 전에 `401`/`403`으로 막힌다.

```json
{
  "status": 400,
  "error": "VALIDATION_ERROR",
  "message": "입력값 검증 실패",
  "validation": {
    "field": "검증 메시지"
  },
  "timestamp": "2026-08-12T12:00:00"
}
```

| HTTP | 대표 `error` | 발생 조건 |
| --- | --- | --- |
| `400` | `VALIDATION_ERROR`, `INVALID_INPUT` | DTO 제약 위반, body 파싱 실패, 필수 query 누락, enum·날짜·숫자 변환 실패 |
| `401` | `UNAUTHORIZED`, `INVALID_TOKEN`, `EXPIRED_TOKEN`, `INVALID_CREDENTIALS` | 인증 정보 없음, 토큰 또는 자격 증명 오류 |
| `403` | `FORBIDDEN`, `ACCESS_DENIED`, `ACCOUNT_NOT_ACTIVE` | 역할·소유권 부족 또는 비활성 계정. Security filter의 직접 응답은 `FORBIDDEN`, MVC advice 경로는 `ACCESS_DENIED` |
| `404` | `RESOURCE_NOT_FOUND` 또는 모듈별 `*_NOT_FOUND` | 대상 리소스 없음 |
| `405` | `METHOD_NOT_ALLOWED` | 경로는 있지만 그 method는 지원하지 않음. `Allow` 헤더가 지원 method를 알린다 |
| `409` | `DATA_INTEGRITY_VIOLATION`, `CONCURRENT_MODIFICATION` 또는 중복 코드 | unique 제약이나 동시 수정 충돌 |
| `413` | `PAYLOAD_TOO_LARGE` 또는 모듈별 `FILE_TOO_LARGE` | 요청 본문이 multipart 상한(파일 20MB)을 넘음 |
| `415` | `UNSUPPORTED_MEDIA_TYPE` | 본문의 `Content-Type`을 읽을 수 없음(JSON 본문을 받는 API에 다른 형식) |
| `429` | `TOO_MANY_REQUESTS` 또는 모듈별 상한(`DAILY_UPLOAD_LIMIT`) | 이메일·로그인 요청 보호 한도 초과, 보호 저장소 장애 시 fail-closed, 하루 업로드 상한 |
| `500` | `INTERNAL_SERVER_ERROR` 또는 모듈별 오류 | 처리되지 않은 내부·외부 연동 오류 |

각 엔드포인트의 `Fail`에는 공통 인증 실패를 반복해서 쓰지 않는다. 인증 표기가 `PUBLIC`이 아니면 `401`, 역할·소유권 조건이 있으면 `403`이 함께 적용된다.

<a id="auth"></a>
## Auth

<a id="token-cookie"></a>
### Token / Cookie

| 항목 | 계약과 필요한 이유 |
| --- | --- |
| Access token | `Authorization: Bearer {accessToken}`. stateless 요청에서 계정·역할을 식별 |
| Refresh cookie | `refresh_token`; access token을 다시 발급할 장기 자격 증명 |
| `HttpOnly`, `Secure`, `Path=/api/auth` | JavaScript 접근과 평문 전송을 막고 cookie 전송 경로를 인증 API로 제한 |
| `SameSite=Lax` | cross-site subrequest에는 cookie를 보내지 않고 top-level safe navigation에는 허용해 일반적인 CSRF 노출을 줄임. CSRF 방어 전체를 대신하지는 않음 |
| `Cache-Control: no-store` | 브라우저·중간 cache가 token 응답을 저장하지 못하게 하는 주 지시자 |
| `Pragma: no-cache` | 현대 HTTP 응답에서는 독립적인 cache 방지 수단이 아니어서 `no-store`와 기능상 중복에 가깝다. 다만 OAuth 2.0 RFC 6749 token response가 두 header를 함께 요구하므로 구형 client/proxy 호환과 규격 준수를 위해 유지 |
| `Max-Age` | refresh cookie 유효 시간을 초 단위로 지정. 발급 시 refresh token 설정 일수×86400, 로그아웃 시 `0`으로 즉시 제거 |
| Rotation | 로그인·OAuth 교환·재발급 시 refresh cookie 발급 또는 교체 |

### 엔드포인트

| Endpoint | Auth | Parameters — 필요한 이유 | Success | Fail |
| --- | --- | --- | --- | --- |
| `POST /api/auth/email/send` | PUBLIC | body `SendEmailRequest` — 인증 대상 이메일과 중복 여부를 확인하고 일회용 링크를 발송 | `204 No Content` | `400 VALIDATION_ERROR`; `409 DUPLICATE_EMAIL`; `429 TOO_MANY_REQUESTS`; `500 EMAIL_SEND_FAILED` |
| `GET /api/auth/email/verify` | PUBLIC | query `token` 필수 — 발송된 일회용 토큰을 이메일과 연결하고 사용 후 제거. 인증 메일의 링크는 정적 화면 `/verify-email.html?token=…`을 열고, 그 화면이 이 API를 부른다 | `200 EmailVerificationResponse` | 누락 `400 INVALID_INPUT`; 만료·없음·이미 사용된 토큰 `404 EMAIL_CODE_NOT_FOUND` |
| `POST /api/auth/register` | PUBLIC | body `RegisterRequest` — local 계정 생성과 이메일 인증 여부·중복 검사에 사용 | `201 RegisterResponse` | `400 VALIDATION_ERROR/EMAIL_NOT_VERIFIED`; `409 DUPLICATE_USERNAME/DUPLICATE_NICKNAME/DATA_INTEGRITY_VIOLATION` |
| `POST /api/auth/login` | PUBLIC | body `LoginRequest` — 자격 증명 검증. 원격 IP는 서버가 로그인 보호에 사용 | `200 AccessTokenResponse` + refresh cookie | `400 VALIDATION_ERROR`; `401 INVALID_CREDENTIALS`; `403 ACCOUNT_NOT_ACTIVE`; `429 TOO_MANY_REQUESTS` |
| `POST /api/auth/logout` | USER | body 없음. JWT의 account ID로 저장된 refresh token을 삭제 | `204 No Content` + refresh cookie 제거 | 인증 `401/403`; 처리되지 않은 저장소 예외 `500 INTERNAL_SERVER_ERROR` |
| `POST /api/auth/token/reissue` | PUBLIC | cookie `refresh_token` 필수 — route는 공개지만 저장된 refresh 자격 증명과 대조해 탈취·폐기된 토큰의 재사용을 막음 | `200 AccessTokenResponse` + refresh cookie 회전 | 누락 `401 UNAUTHORIZED`; `401 INVALID_TOKEN/EXPIRED_TOKEN`; `403 ACCOUNT_NOT_ACTIVE`; `404 USER_NOT_FOUND` |
| `POST /api/auth/oauth2/exchange` | PUBLIC | body `OAuth2ExchangeRequest` — OAuth 성공 후 받은 일회용 code를 계정 토큰으로 교환 | `200 AccessTokenResponse` + refresh cookie | `400 VALIDATION_ERROR/INVALID_INPUT`; `401 INVALID_TOKEN`; `403 ACCOUNT_NOT_ACTIVE`; `404 USER_NOT_FOUND` |
| `GET /api/user/account` | USER | body 없음. JWT account ID로 현재 계정 조회 | `200 AccountResponse` | 인증 `401/403`; `404 USER_NOT_FOUND` |
| `PATCH /api/user/account/nickname` | USER | body `AccountUpdateRequest` — 새 공개 닉네임 지정 | `204 No Content` | `400 VALIDATION_ERROR`; 인증·비활성 `401/403`; `404 USER_NOT_FOUND`; `409 DUPLICATE_NICKNAME` |
| `PATCH /api/user/account/password` | USER | body `PasswordUpdateRequest` — 현재 비밀번호로 본인 확인 후 새 비밀번호 저장 | `204 No Content`; 기존 refresh token 폐기 | `400 VALIDATION_ERROR/INVALID_PASSWORD/OAUTH_PASSWORD_UPDATE_NOT_ALLOWED`; 인증·비활성 `401/403`; `404 USER_NOT_FOUND` |
| `PUT /api/admin/accounts/{accountId}/roles/admin` | ADMIN | path `accountId` — 기존 관리자만 다른 활성 계정에 ADMIN 권한 부여. 본인 승격은 거절 | `204 No Content`; 이미 ADMIN이면 동일하게 성공 | 인증 `401/403`; 대상 없음 `404 USER_NOT_FOUND` |

### 요청 DTO와 파라미터 이유

| DTO.field | 제약 | 필요한 이유 |
| --- | --- | --- |
| `SendEmailRequest.email` | 필수, email 형식; trim·lowercase 정규화 | 인증 링크의 수신자이자 verified-email key |
| `RegisterRequest.username` | 필수, 4~20자 영문·숫자 | local 로그인 식별자 |
| `RegisterRequest.password` | 필수, 최소 8자, 영문 대·소문자·숫자·`@$!%*?&`만 쓸 수 있고 각각 1자 이상 포함. 그 밖의 문자(`#`, 공백, 한글 등)가 있으면 `400 VALIDATION_ERROR` | local 계정 자격 증명 강도 보장 |
| `RegisterRequest.email` | 필수, email 형식 | 사전 인증 완료 여부와 계정 연락처 확인 |
| `RegisterRequest.nickname` | 필수, 2~20자 한글·영문·숫자·`_` | 화면에 보일 고유 표시명 |
| `LoginRequest.username` | 필수, 4~20자 영문·숫자 | 인증할 local 계정 조회 |
| `LoginRequest.password` | 필수 | 저장된 password hash와 대조 |
| `OAuth2ExchangeRequest.code` | 필수 | OAuth 성공 handler가 만든 일회용 교환 자격 증명 |
| `AccountUpdateRequest.nickname` | 필수, 2~20자 한글·영문·숫자·`_` | 변경할 공개 표시명 |
| `PasswordUpdateRequest.currentPassword` | 필수 | 변경 요청자 본인 확인 |
| `PasswordUpdateRequest.newPassword` | 필수, 8~100자 | 새 password hash의 원문 |

### 응답 DTO

| DTO | 필드 |
| --- | --- |
| `EmailVerificationResponse` | `message`, `email` |
| `RegisterResponse` | `accountId`, `message` |
| `AccessTokenResponse` | `grantType`, `accessToken` |
| `AccountResponse` | `username`, `nickname`, `provider`, `isOAuthUser`, `roles` |

<a id="study"></a>
## Study

사용자가 올린 자료로 학습한다. LLM은 문제 초안만 만들고 채점하지 않는다. 모든 데이터는 계정 소유이며, 남의 자료는 `403`이 아니라 `404`로 숨긴다.

### 엔드포인트

| Endpoint | Auth | Parameters — 필요한 이유 | Success | Fail |
| --- | --- | --- | --- | --- |
| `POST /api/study/sources` | USER | body `SourceRequest` — 학습할 자료. 저장 직후 문제 생성을 비동기로 시작 | `201 IdResponse`; 상태는 `GENERATING` | `400 VALIDATION_ERROR`(60만 자 초과 포함); 오늘 20개를 이미 올림 `429 DAILY_UPLOAD_LIMIT`; 인증 `401/403` |
| `POST /api/study/sources/files` | USER | multipart `file` 필수, `title` 선택(비우면 파일 이름. 100자를 넘으면 거절하지 않고 100자에서 자른다) — 글자를 뽑을 파일 | `201 IdResponse`; 상태는 `GENERATING` | 모르는 형식·NUL이 든 텍스트 `400 UNSUPPORTED_FILE`; `file` 없음·multipart가 깨짐 `400 INVALID_INPUT`; 20MB 초과 `413 PAYLOAD_TOO_LARGE`(서블릿 multipart 상한. 같은 상한의 `413 FILE_TOO_LARGE`는 이 상한을 거치지 않고 부를 때만 난다); 300쪽 초과 `422 TOO_MANY_PAGES`; 암호·손상 `422 UNREADABLE_FILE`; 30초 초과 `422 CONVERSION_TIMEOUT`; 변환 메모리 초과 `422 CONVERSION_MEMORY_LIMIT`; 글자 없음 `422 NO_TEXT_FOUND`; 60만 자 초과 `422 TEXT_TOO_LONG`; 오늘 20개를 이미 올림 `429 DAILY_UPLOAD_LIMIT`; 다른 변환 중 `503 CONVERSION_BUSY` |
| `GET /api/study/sources` | USER | 없음 | `200 List<SourceSummary>` 최신순(히스토리) | 인증 `401/403` |
| `GET /api/study/sources/{sourceId}` | USER | path `sourceId` | `200 SourceDetail`; 생성이 끝나면 `questionStatus=READY` | 남의 자료·없는 자료 `404 SOURCE_NOT_FOUND` |
| `DELETE /api/study/sources/{sourceId}` | USER | path `sourceId` | `204 No Content`; 문서의 문제도 함께 지운다 | 남의 문서·없는 문서 `404 SOURCE_NOT_FOUND`; 막 끝나는 생성과 겹치면 `409 CONCURRENT_MODIFICATION`(다시 지우면 된다) |
| `POST /api/study/questions/{questionId}/answers` | USER | path `questionId`, body `AnswerRequest` — 내 답 | `200 AnswerResult`; 맞든 틀리든 정답·근거를 준다 | 답 200자 초과 `400 VALIDATION_ERROR`; 이미 맞힌 문제 `409 ALREADY_SOLVED`; 동시 제출의 패자 `409 CONCURRENT_MODIFICATION`; 남의 문제·없는 문제 `404 QUESTION_NOT_FOUND` |

### 요청 DTO와 파라미터 이유

| DTO.field | 제약 | 필요한 이유 |
| --- | --- | --- |
| `SourceRequest.title` | 필수, 100자 이하 | 목록에 표시 |
| `SourceRequest.content` | 필수, 600000자 이하. NUL(U+0000)은 지우고 저장한다(제목과 파일에서 뽑은 글자도 같다) | 문제와 근거 검증의 원문. LLM에는 4000자 이하면 그대로, 길면 문서 전체를 8구간으로 나눠 구간마다 500자 안팎을 줄·문장 경계에 맞춰 떼어 보낸다. 근거 검증은 원문 전체로 한다 |
| `AnswerRequest.answer` | 200자 이하, 선택. 비어 있으면 틀림 | 정답 용어와 비교할 내 답 |

### 응답 DTO

| DTO | 필드 |
| --- | --- |
| `IdResponse` | `id` |
| `SourceSummary` | `id`, `title`, `questionStatus`, `questionCount`, `unsolvedCount`(아직 못 맞힌 수), `wrongCount`(그중 한 번 이상 틀린 수), `createdAt` |
| `SourceDetail` | `id`, `title`, `questionStatus`, `draftedQuestionCount`(LLM이 낸 문제 초안 수), `discardedQuestionCount`(쓸 수 없어 버린 초안 수. 아래 "남기는 조건"에 맞지 않은 것), `extractionNotes`(파일에서 글자를 뽑으며 놓친 것, 한 줄에 하나. 붙여넣기는 빈 목록), `questions`, `emptyReason`(생성이 끝나 `READY`인데 문제가 0개일 때의 이유. 생성 중이거나 문제가 있으면 null), `createdAt`. 본문 글자와 정답·근거는 주지 않는다 |
| `QuestionView` | `id`, `question`, `solved`, `wrongCount` |
| `AnswerResult` | `correct`, `answer`(정답 용어), `evidence`(근거 문장), `wrongCount`(이 문제를 틀린 횟수) |

### 규칙

| 규칙 | 내용 |
| --- | --- |
| 남기는 조건 | 넷을 모두 만족해야 남긴다. ① 문제가 비어 있지 않고 500자 이하 ② 근거가 1000자 이하이고 자료에 그대로 있다(공백·NFC 차이 무시, 공백 정리 후 8자 이상) ③ 정답이 비어 있지 않고 100자 이하이며 근거 안에 그대로 있다(공백·NFC 차이 무시) ④ 문제 안에 정답이 없다(채점과 같은 정규화로 비교). 문제에 정답이 보이는 초안은 버리지 않고, 근거 문장에서 정답이 나오는 자리를 모두 `____`로 비운 빈칸 문제로 바꾼다(정답은 채점처럼 NFKC로 맞추고 공백·대소문자 차이를 무시해 찾는다). 바꾼 문제도 ①의 500자와 ④를 다시 본다. 바꾼 초안은 버린 수에 넣지 않는다 |
| 문제 생성 | 자료 저장을 커밋한 뒤 메모리 실행기에서 LLM을 부른다. LLM 호출은 서버 전체에서 한 번에 하나다. 뒤 생성은 앞 생성이 끝날 때까지 기다리고, 기다린 시간은 LLM 요청 제한 시간(기본 60초)에 들어가지 않는다. 보낼 글자는 `ExcerptPicker`가 4000자 안으로 고른다. 남기는 조건에 맞지 않는 초안은 버리고 그 수를 남긴다. 남은 초안은 8개까지 저장한다. 초안이 0개면 `emptyReason`은 "AI가 응답하지 않았어요. 잠시 뒤 다시 올려 주세요."이고, 초안을 모두 버렸으면 버린 수를 알린다 |
| 재시작 | 생성은 메모리 실행기에서 돌아 재시작하면 사라진다. 기동 직후 `GENERATING`에 머문 자료의 생성을 다시 맡긴다(인스턴스 하나 전제). 같은 자료의 생성이 두 번 돌아도 저장은 `GENERATING`일 때 한 번만 한다. 종료 중 끊긴 생성은 저장하지 않아 `GENERATING`으로 남고 다음 기동에 다시 맡는다. 종료 중이라 생성을 맡기지 못해도 업로드는 `201`로 끝나고 자료는 다음 기동에 생성된다 |
| 하루 상한 | 계정마다 오늘(Asia/Seoul) 올린 자료가 지운 것까지 20개면 더 받지 않는다. 올릴 때마다 LLM을 한 번 부르기 때문이다. 문서와 따로 쌓는 업로드 기록(`study_uploads`)을 세므로 문서를 지워도 줄지 않는다. 세는 시점과 저장하는 시점 사이 경합으로 몇 개 넘을 수 있다 |
| 글자 뽑기 | 형식은 파일 앞 바이트로 판별한다(PDF `%PDF-`, HWP OLE2 서명, HWPX는 zip이고 `mimetype`이 `application/hwp+zip`(다른 zip은 400)). 텍스트만 확장자(`.txt`·`.md`)로 고르고 UTF-8로 읽는다. 깨지면 MS949로 읽는다. PDF·HWP·HWPX는 별도 JVM 프로세스(힙 256MB, 30초, 외부 DTD·엔티티 차단, 앱 환경변수 없이)에서 읽고, 서버 전체에서 한 번에 하나만 변환한다(10초 기다려도 자리가 없으면 503). 뽑은 글자가 60만 자를 넘으면 변환 프로세스가 `422 TEXT_TOO_LONG`으로 끝내 그 글자는 앱에 오지 않는다. 텍스트 파일도 60만 자에 들 수 없는 크기면 글자로 풀기 전에 같은 오류로 거절한다. 표는 줄글로 풀고, 빠진 그림·표 수와 글자 없는 쪽(스캔일 수 있음)을 `extractionNotes`로 알린다. 원본 파일은 저장하지 않는다 |
| 채점 | 답과 정답 용어를 NFKC로 맞추고(전각 영문·숫자도 보통 글자로 본다) 공백을 모두 지우고 소문자로 바꿔 같으면 맞다. 문서에 나온 용어가 아닌 답(동의어·약어·다른 표기)은 틀리다. 조사가 붙은 답은 틀리다. 맞으면 `solved`, 틀리면 `wrongCount`가 오른다. LLM을 부르지 않는다 |
| 중복·동시 제출 | 이미 맞힌 문제는 받지 않는다(`409 ALREADY_SOLVED`). 동시에 들어온 두 제출은 `@Version`으로 한 번만 반영한다 |
| 히스토리·복습 | 처음 풀기와 복습하기는 같은 화면이다. 그 문서의 `solved=false` 문제를 차례로 푼다. 맞힌 문제는 빠지고, 틀린 문제는 맞힐 때까지 남는다 |
| 삭제 | 문서를 지우면 외래 키 CASCADE로 문제도 지운다. 생성 중에 지워지면 생성 작업은 저장 없이 끝난다. 지워도 그날 올린 수는 하루 상한에 그대로 센다 |

### 주요 enum

| Enum | 값 |
| --- | --- |
| `QuestionStatus` | `GENERATING`, `READY` |
