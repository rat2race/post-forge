# Account Policy

> Current status: 계정/로그인/프로필/닉네임/비밀번호 변경은 현재 구현 범위다.
> 회원 탈퇴는 target policy다. 탈퇴 API는 아직 구현되지 않았고, 계정 상태 enum은 `ACTIVE`/`SUSPENDED`/`DELETED`로 준비되어 있다.

PostForge 계정 정책은 회원가입, 로그인, 프로필, 닉네임 변경, 비밀번호 변경, 회원 탈퇴를 다룬다.
외부 API의 로그인 식별자 이름은 `username`, 저장 column은 `accounts.user_id`다. 인증 이후 계정 식별과 소유권 판단은 `accounts.id` 기반 `accountId`를 기준으로 한다.

> 문서 경계: 이 문서는 계정 lifecycle policy만 정의한다. Auth endpoint/DTO/status는 `../api/README.md#auth`, 인증 runtime 구조는 `../architecture/authentication.md`를 따른다.

## Current: Registration

- 비회원은 이메일 인증을 완료한 뒤 회원가입할 수 있다.
- `username`, 이메일, 닉네임은 중복될 수 없다.
- 일반 계정의 비밀번호는 단방향 해시로 저장한다.
- OAuth 계정은 provider와 provider user id 조합으로 식별한다.
- 가입한 계정은 기본 회원 권한을 가진다.

## Current: Login

- 비회원은 일반 로그인 또는 OAuth 로그인을 할 수 있다.
- 로그인 성공 시 access token과 refresh token을 발급한다.
- refresh token은 서버 저장소에 보관하고 재발급 시 rotation한다.
- 로그아웃은 서버에 저장된 refresh token을 무효화한다.
- 반복 실패와 과도한 로그인 시도는 rate limit과 잠금 정책으로 제한한다.

## Current: Profile

- 회원은 본인 프로필만 조회할 수 있다.
- 프로필 응답에는 각 endpoint DTO가 정의한 계정 식별자, 이메일, 닉네임, provider, 권한, 생성/수정 시각만 포함한다.
- 비밀번호 해시, refresh token, provider access token 같은 민감 정보는 응답하지 않는다.

## Current: Nickname

- 회원은 본인 닉네임을 변경할 수 있다.
- 닉네임은 전체 계정에서 중복될 수 없다.
- 닉네임 변경은 이후 계정 응답과 새 토큰 발급에 반영한다.
- 기존 게시글과 댓글에 저장된 작성자 닉네임 스냅샷은 변경하지 않는다.
- 닉네임은 표시 이름이며 권한 판단 기준이 아니다.

## Current: Password

- 일반 계정은 현재 비밀번호 검증 후 비밀번호를 변경할 수 있다.
- 새 비밀번호는 저장 전에 단방향 해시로 암호화한다.
- OAuth 전용 계정은 로컬 비밀번호가 없으므로 비밀번호 변경을 허용하지 않는다.
- 비밀번호 변경 후에는 기존 refresh token을 무효화하고 재로그인을 요구한다.

## Target: Withdrawal And Retention

> 탈퇴 API는 현재 구현되지 않았다. 아래는 target policy다.

- 회원은 본인 계정만 탈퇴할 수 있다.
- 탈퇴는 계정을 `AccountStatus.DELETED` 상태로 바꾸는 soft delete로 처리한다.
- 탈퇴한 계정의 `username`, 이메일, 닉네임, provider identity는 재사용하지 않는다.
- 탈퇴 계정은 로그인, 토큰 재발급, 프로필 조회, 게시글/댓글 작성, 좋아요 변경을 할 수 없다.
- 탈퇴 후에도 기존 게시글과 댓글의 작성자 스냅샷은 보존한다.
- 보존 의무가 끝난 개인정보는 별도 정리 작업에서 익명화하거나 삭제한다.

## Error Rules

- 인증되지 않은 계정 조회/변경 요청은 `401 Unauthorized`로 처리한다.
- 본인이 아닌 계정 변경 요청은 `403 Forbidden`으로 처리한다.
- 중복 `username`, 이메일, 닉네임은 `409 Conflict` 의미로 처리한다.
- 현재 비밀번호가 일치하지 않으면 비밀번호를 변경하지 않는다.
- OAuth 계정의 비밀번호 변경 요청은 정책 위반으로 실패 처리한다.
