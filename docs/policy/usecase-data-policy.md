# Use Case Data Policy

이 문서는 유스케이스별 data read/write ownership만 정리한다. HTTP contract는 `../api/`, 사용자 흐름은 `../learning/postforge-user-scenarios.md`, schema 정본은 `../database/schema-ownership.md`를 따른다.

`Target` 절의 저장소는 현재 code-backed schema가 아니다.

## Auth

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 이메일 인증 발송 | Guest | `accounts.email`, Redis `email_verify_send:*` | `email_verify_token:{token}`, Redis `email_verify_send:*` |
| 이메일 인증 확인 | Guest | `email_verify_token:{token}` | token 삭제, `email_verified:{email}` |
| 회원가입 | Guest | `email_verified:{email}`, `accounts.user_id`, `accounts.email`, `accounts.nickname` | `accounts`, `account_roles`, 인증 상태 삭제 |
| 로그인 | Guest | `accounts.user_id`, `accounts.user_pw`, `accounts.nickname`, `account_roles`, `auth:login:*` | `refresh_token:{accountId}`, 로그인 보호 상태 |
| 로그아웃 | Member | 인증 principal | `refresh_token:{accountId}` 삭제 |
| 토큰 재발급 | Member | refresh token claims/store, `accounts`, `account_roles` | 새 `refresh_token:{accountId}` |

## Public Board

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 게시글 목록·검색 | Guest, Member | `posts`, `post_tags`, 파생 count | 없음 |
| 게시글 상세 | Guest, Member | `posts`, `post_file`, `post_tags`, 출시 뉴스이면 `post_reference_links` | Redis view count와 중복 조회 방지 key |
| 게시글 작성 | Member | 인증 principal, 첨부 file id | `posts`, `post_tags`, `post_file.post_id` |
| 게시글 수정 | Member, Admin | `posts`, 기존·신규 첨부 file | `posts`, `post_file.post_id` |
| 게시글 삭제 | Member, Admin | `posts`, 연결된 file/cache | `posts` 삭제, file 연결 해제, Redis view count 정리 |

## Source / News Ingest

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 수집 키워드 관리 | Admin | `tracked_keywords` (DB 직접 입력) | `tracked_keywords` |
| 뉴스 문서 수집 | Admin, System | News source adapter 설정, keyword/topics | `vector_store` document embeddings |
| 출시 뉴스 자동 게시 | Admin, System | News 후보, `post_reference_links.canonical_url`, daily cap metadata, AI draft port | `posts`, `post_tags`, `post_reference_links` |

출시 뉴스 gate와 skip reason은 [통합 API 명세의 Ingest](../api/README.md#ingest)를 따른다.

## Target: Digest Subscription

이 계획의 정본은 [ADR-005](../decisions/adr-005-subscription-information-service.md)다. 구독 단위는 분야(board category)이고, 데일리 요약은 게시글로 공개 게시하면서 구독자에게 메일로도 발송한다. 키워드 단위 사이트 내 알림은 제외됐다.

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 분야 구독 관리 | Member | 본인 `digest_subscriptions` | `digest_subscriptions` |
| 데일리 요약 생성·게시 | System | 어제 `posts`(PRODUCT_LAUNCH_NEWS, 분야별) | `posts`(DAILY_DIGEST) |
| 요약 메일 발송 | System | `digest_subscriptions`, 당일 DAILY_DIGEST `posts` | `digest_deliveries` (멱등키 `subscription_id + digest_date`, 성공 시 `sent_at`) |

## Comment

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 댓글 작성 | Member | `posts`, 부모 `comments` | `comments` |
| 댓글 조회 | Guest, Member | `comments`, like count, 본인 like | 없음 |
| 댓글 수정 | Member, Admin | `comments.id`, `comments.account_id` | content/updated time |
| 댓글 삭제 | Member, Admin | comment ownership, 하위 댓글 | `comments` 삭제, 파생 count 갱신 |

## Like

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 게시글 좋아요/취소 | Member | `posts`, `post_like`, Redis guard | `post_like`, `posts.like_count`, Redis guard |
| 댓글 좋아요/취소 | Member | `comments`, `comment_like`, Redis guard | `comment_like`, `comments.like_count`, Redis guard |

## Profile And Account

| 유스케이스 | Actor | Read 데이터 | Write 데이터 |
| --- | --- | --- | --- |
| 프로필 조회 | Member | `accounts`, `account_roles` | 없음 |
| 닉네임 변경 | Member | `accounts.nickname` | nickname/updated time |
| 비밀번호 변경 | Member | `accounts`, provider | password/updated time, refresh token 삭제 |
| 회원 탈퇴 (Target) | Member | account 상태, 보존 대상 snapshot | `accounts.status=DELETED`, refresh token 삭제 |
