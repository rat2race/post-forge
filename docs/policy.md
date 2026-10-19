# 정책

권한·계정·삭제·AI 비용의 invariant를 이 문서가 소유한다. Endpoint/DTO/status는 [API 명세](./api/README.md), schema column ownership은 [DB Schema Ownership](./database/schema-ownership.md), 모듈 경계와 요청 흐름은 [architecture](./architecture/module-dependencies.md)·[요청 흐름](./architecture/flows.md)을 따른다.

현재 PostForge는 사용자가 올린 자료로 학습하는 서비스다([ADR-008](./decisions/adr-008-switch-to-learning-platform.md), [ADR-009](./decisions/adr-009-simplify-learning-flow.md)). 로그인은 유지하고, 뉴스 수집·자동 게시·데일리 종합과 게시판은 지웠다.

## Access

> Current: 회원 본인의 학습 자료, 관리자 권한 부여.
> Target: 회원 탈퇴 API.

PostForge 접근 정책은 회원의 학습과 운영자의 관리 작업을 구분한다.
권한 판단은 닉네임이나 로그인 `username`이 아니라 인증된 `account_id`를 기준으로 한다.

### Current Invariants

- 권한과 소유권은 인증된 `account_id`로 판단한다.

### Guest

- 회원가입과 로그인을 할 수 있다.
- 학습 기능은 사용할 수 없다.

### Member

- 본인 계정을 조회하고 닉네임·비밀번호를 변경할 수 있다.
- 본인 자료로 학습 기능(`/api/study/**`)을 쓸 수 있다. 다른 회원의 자료·문제는 볼 수 없다.

### Admin

- 다른 활성 계정에 ADMIN 권한을 줄 수 있다. 본인 승격은 하지 않는다.
- 일반 회원의 개인정보를 변경하는 권한은 이 정책에 포함하지 않는다.

### Write Boundary

- AI 기능은 인증된 Member/Admin의 명시적 요청에서만 실행한다.

### Target

- 회원 탈퇴 권한은 [Account](#target-withdrawal-and-retention)의 target policy를 따른다.

## Account

> Current status: 계정/로그인/프로필/닉네임/비밀번호 변경은 현재 구현 범위다.
> 회원 탈퇴는 target policy다. 탈퇴 API는 아직 구현되지 않았고, 계정 상태 enum은 `ACTIVE`/`SUSPENDED`/`DELETED`로 준비되어 있다.

PostForge 계정 정책은 회원가입, 로그인, 프로필, 닉네임 변경, 비밀번호 변경, 회원 탈퇴를 다룬다.
외부 API의 로그인 식별자 이름은 `username`, 저장 column은 `accounts.username`이다. 인증 이후 계정 식별과 소유권 판단은 `accounts.id` 기반 `accountId`를 기준으로 한다. 인증 runtime 구조는 [Authentication Architecture](./architecture/authentication.md)를 따른다.

### Current: Registration

- 비회원은 이메일 인증을 완료한 뒤 회원가입할 수 있다.
- `username`, 이메일, 닉네임은 중복될 수 없다.
- 일반 계정의 비밀번호는 단방향 해시로 저장한다.
- OAuth 계정은 provider와 provider user id 조합으로 식별한다.
- 가입한 계정은 기본 회원 권한을 가진다.

### Current: Login

- 비회원은 일반 로그인 또는 OAuth 로그인을 할 수 있다.
- 로그아웃은 서버에 저장된 refresh token을 무효화한다.
- 반복 실패와 과도한 로그인 시도는 rate limit과 잠금 정책으로 제한한다.

### Current: Profile

- 회원은 본인 프로필만 조회할 수 있다.
- 프로필 응답 필드 집합의 정본은 [API 명세 Auth](./api/README.md#auth)의 `AccountResponse`다.
- 비밀번호 해시, refresh token, provider access token 같은 민감 정보는 응답하지 않는다.
- 로그에는 요청 값(비밀번호 등), 이메일·닉네임, 인증 토큰과 그 URL을 남기지 않는다. 검증 실패는 필드 이름과 위반 코드만, 경로 변수 변환 실패는 변수 이름과 기대 타입만, 무결성 위반은 SQLState와 제약 이름만, 메일 발송 실패는 예외 종류만 남긴다.

### Current: Nickname

- 회원은 본인 닉네임을 변경할 수 있다.
- 닉네임은 전체 계정에서 중복될 수 없다.
- 닉네임 변경은 이후 계정 응답에 반영한다. 토큰에는 닉네임이 없다.
- 닉네임은 표시 이름이며 권한 판단 기준이 아니다.

### Current: Password

- 일반 계정은 현재 비밀번호 검증 후 비밀번호를 변경할 수 있다.
- 새 비밀번호는 저장 전에 단방향 해시로 암호화한다.
- OAuth 전용 계정은 로컬 비밀번호가 없으므로 비밀번호 변경을 허용하지 않는다.
- 비밀번호 변경 후에는 기존 refresh token을 무효화하고 재로그인을 요구한다.

### Target: Withdrawal And Retention

- 회원은 본인 계정만 탈퇴할 수 있다.
- 탈퇴는 계정을 `AccountStatus.DELETED` 상태로 바꾸는 soft delete로 처리한다.
- 탈퇴 시 저장된 refresh token을 삭제한다.
- 탈퇴한 계정의 `username`, 이메일, 닉네임, provider identity는 재사용하지 않는다.
- 탈퇴 계정은 로그인, 토큰 재발급, 계정 조회, 학습 기능을 쓸 수 없다.
- 보존 의무가 끝난 개인정보는 별도 정리 작업에서 익명화하거나 삭제한다.

## Delete

> Current status: 계정 탈퇴는 `AccountStatus.DELETED` soft delete로 설계하지만 탈퇴 API는 아직 구현되지 않았다.

PostForge 삭제 정책은 일반 사용자에게 리소스를 더 이상 노출하지 않는 것을 기준으로 한다.

### Study Document

- 문서 삭제는 올린 본인만 할 수 있다.
- 문서를 지우면 그 문서의 문제도 함께 물리 삭제한다.
- 원본 파일은 처음부터 저장하지 않는다. 문서 내용으로 남는 것은 뽑은 글자와 문제뿐이다.
- 지워도 업로드 기록(계정 id와 올린 시각)은 남긴다. 하루 업로드 상한을 세는 데만 쓰고, 문서 내용은 담지 않는다.

### Visibility

- 삭제된 리소스는 식별자를 재사용하지 않는다.
- 삭제된 리소스는 일반 사용자에게 존재하지 않는 리소스처럼 보인다(404).
- 운영 감사나 복구를 위한 내부 조회는 일반 사용자 API와 분리한다.
- soft delete로 전환하면 물리 삭제는 별도 보존 기간과 정리 작업으로 처리한다.

## Uploaded Content

> Current: 사용자가 올린 문서와 그 문서로 만든 문제는 올린 사람만 본다.

- 공유·공개 기능을 두지 않는다. 링크 공유도, 다른 서비스(기술 블로그 등)로 옮기는 기능도 만들지 않는다.
- 서비스가 자료를 가져오지 않는다. URL로 가져오기 기능을 만들지 않는다.
- 업로드 화면에 개인 학습용이라는 고지를 띄운다.
- 운영자는 사용자 문서를 데모나 학습 데이터 같은 다른 용도로 쓰지 않는다.
- LLM은 직접 띄운 것만 쓴다. 외부 LLM API로 바꾸려면 이 절부터 다시 정한다.
- 원본 파일은 저장하지 않는다. 뽑은 글자와 문제만 남긴다.

## AI Cost

> Current: 학습 문제 초안 생성, public read path AI 호출 금지, LLM 결과의 근거 검증(LLM 없이 결정적으로 처리), shared `TextGenerationClient` metric/log.

PostForge의 AI 정책은 기능보다 비용 통제를 우선한다. AI는 모든 요청의 기본 동작이 아니라 명시적으로 실행되는 작업이다.

### Current Invariants

- 사용자 AI 기능은 인증된 사용자가 자료를 올릴 때만 실행한다(문제 초안 생성 1회).
- 자료는 계정마다 하루 20개까지 올릴 수 있고, 그날 지운 자료도 센다. 올릴 때마다 LLM을 한 번 부르기 때문이다.
- 학습 자료 목록·상세 조회는 AI를 호출하지 않는다. LLM을 부르는 study 경로는 문제 생성뿐이다.
- 학습 AI는 채점하지 않는다. 문제는 근거 문장이 자료에, 정답 용어가 그 근거 안에 그대로 있어야 저장된다(ADR-008).
- 풀기·채점은 정답 용어와 결정적으로 비교한다. AI를 호출하지 않는다.
- 현재 호출은 shared `TextGenerationClient`의 metric/log 대상이다.

### Current AI Boundary

AI를 사용하지 않는 조회와 모델 생성 요청을 구분한다.

- DB 조회와 채점(정답 용어 비교)는 AI 호출이 아니다.
- 학습 문제 초안 생성은 AI 호출이다.
