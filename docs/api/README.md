# PostForge API 명세

컨트롤러, 요청·응답 record, `SecurityConfig`, `GlobalExceptionHandler`를 기준으로 한 단일 명세다.

## 공통

### 인증

`USER`로 표시한 요청은 `Authorization: Bearer {accessToken}`이 필요하다. 토큰이 없거나 틀리거나 만료됐으면 `401 UNAUTHORIZED`다.

### 오류 응답

모든 오류는 같은 형태다.

```json
{ "code": "POST_NOT_FOUND", "message": "게시글을 찾을 수 없습니다" }
```

| status | code | 상황 |
|---|---|---|
| 400 | `INVALID_INPUT` | 입력 검증 실패(메시지는 첫 번째 위반 필드의 메시지), 읽을 수 없는 JSON, 잘못된 경로 변수 |
| 400 | `INVALID_COMMENT_PARENT`, `REPLY_DEPTH_EXCEEDED` | 답글 규칙 위반 |
| 401 | `UNAUTHORIZED`, `INVALID_CREDENTIALS` | 인증 없음·실패, 로그인 실패 |
| 403 | `FORBIDDEN` | 남의 글·댓글 수정·삭제 |
| 404 | `NOT_FOUND`, `POST_NOT_FOUND`, `COMMENT_NOT_FOUND` | 없는 경로·글·댓글 |
| 405 | `METHOD_NOT_ALLOWED` | 지원하지 않는 메서드. `Allow` 헤더를 붙인다 |
| 409 | `DUPLICATE_USERNAME`, `DUPLICATE_NICKNAME`, `CONFLICT` | 아이디·닉네임 중복, 동시 요청이 제약 조건에 막힘 |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | JSON이 아닌 본문 |
| 500 | `INTERNAL_ERROR` | 처리하지 못한 오류 |

### 페이지 응답

목록은 `page`(0부터)와 `size`를 받는다. 음수 `page`는 0으로, `size`는 1~100으로 맞춘다. 정렬은 엔드포인트마다 고정이고 `sort`는 받지 않는다.

`PageResponse`: `content`, `page`, `size`, `totalElements`, `totalPages`, `numberOfElements`, `first`, `last`, `empty`.

## Auth

| method | path | 인증 | 요청 | 성공 응답 |
|---|---|---|---|---|
| POST | `/api/auth/register` | PUBLIC | `{username, password, nickname}` | `201 {accountId}` |
| POST | `/api/auth/login` | PUBLIC | `{username, password}` | `200 {accessToken}` |

- `username`: 영문·숫자 4-20자. `password`: 8-64자, 영문 대소문자·숫자·특수문자(`@$!%*?&`)만 쓰고 각각 하나 이상. `nickname`: 한글·영문·숫자·밑줄 2-20자.
- 아이디·닉네임이 이미 있으면 `409 DUPLICATE_USERNAME`·`DUPLICATE_NICKNAME`. 같은 값으로 동시에 가입하면 늦은 쪽이 `409 CONFLICT`.
- 로그인 실패는 아이디가 없든 비밀번호가 틀리든 `401 INVALID_CREDENTIALS`.
- access token 하나만 발급한다. 만료는 `jwt.access-token-validity`(기본 12시간)다. 로그아웃은 클라이언트가 토큰을 버리는 것이고, 서버에는 세션도 토큰 저장소도 없다.

## 운영

| path | 인증 |
|---|---|
| `/actuator/health` | PUBLIC |
| `/actuator/prometheus` | Basic 인증(`MONITORING_USERNAME`, `MONITORING_PASSWORD`) |

## Posts

| method | path | 인증 | 요청 | 성공 응답 |
|---|---|---|---|---|
| POST | `/api/posts` | USER | `{title, content}` | `201 PostResponse` |
| GET | `/api/posts?keyword=&page=0&size=20` | PUBLIC | | `200 PageResponse<PostSummary>` |
| GET | `/api/posts/{postId}` | PUBLIC | | `200 PostResponse` |
| PUT | `/api/posts/{postId}` | USER, 작성자 | `{title, content}` | `200 PostResponse` |
| DELETE | `/api/posts/{postId}` | USER, 작성자 | | `204` |

- `title` 2-100자, `content` 10-10000자.
- 목록은 최신순(`createdAt` 내림차순) 고정이다. `keyword`가 있으면 제목이나 본문에 그 문자열이 들어간 글만 대소문자 구분 없이 고른다.
- `PostSummary`: `id, title, nickname, views, likeCount, commentCount, createdAt`. 본문은 싣지 않는다.
- `PostResponse`: `id, accountId, nickname, title, content, views, likeCount, isLiked, createdAt, modifiedAt`.
- 남의 글을 고치거나 지우면 `403 FORBIDDEN`. 글을 지우면 댓글과 좋아요도 함께 지워진다.

## Comments

| method | path | 인증 | 요청 | 성공 응답 |
|---|---|---|---|---|
| POST | `/api/posts/{postId}/comments` | USER | `{parentId?, content}` | `201 CommentResponse` |
| GET | `/api/posts/{postId}/comments?page=0&size=50` | PUBLIC | | `200 PageResponse<CommentResponse>` |
| PUT | `/api/posts/{postId}/comments/{commentId}` | USER, 작성자 | `{content}` | `200 CommentResponse` |
| DELETE | `/api/posts/{postId}/comments/{commentId}` | USER, 작성자 | | `204` |

- `content` 2-500자. 목록은 작성 순(`createdAt` 오름차순) 고정이다.
- `parentId`를 주면 답글이다. 부모는 같은 글의 댓글이어야 하고(`400 INVALID_COMMENT_PARENT`), 답글에는 답글을 달 수 없다(`400 REPLY_DEPTH_EXCEEDED`). 없는 부모는 `404 COMMENT_NOT_FOUND`.
- 없는 글에 쓰면 `404 POST_NOT_FOUND`. 목록은 없는 글이면 빈 페이지다.
- 경로의 글에 속하지 않은 댓글을 고치거나 지우면 `404 COMMENT_NOT_FOUND`, 남의 댓글이면 `403 FORBIDDEN`.
- `CommentResponse`: `id, postId, parentId, accountId, nickname, content, likeCount, isLiked, createdAt, modifiedAt`.
- 댓글을 지우면 그 답글과 좋아요도 함께 지워진다.
