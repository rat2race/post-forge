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
