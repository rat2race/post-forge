# ADR-009 목록의 정렬 필드는 허용 목록으로 받는다

## 배경

글 목록과 댓글 목록은 `sort` 파라미터를 Spring `Pageable`로 받아 그대로 쿼리에 넘겼다.

- 엔티티에 없는 필드(`sort=foo`, `sort=password`, `sort=account.id`)는 repository에서 예외가 나 `500`이었다(2026-11-06, 2026-11-18 확인).
- 엔티티에 있기만 하면 무엇이든 정렬됐다. `sort=tags`·`sort=comments`도 `200`이었고, `sort=content` 같은 인덱스 없는 열 정렬은 글 전체를 읽어 정렬한다.

프론트가 보내는 값은 글 목록 `createdAt`·`views`·`likeCount`, 댓글 목록 `createdAt`뿐이다.

## 결정

컨트롤러마다 허용 필드를 두고, 그 밖의 필드가 하나라도 있으면 `400 INVALID_INPUT`으로 거절한다.

| 목록 | 허용 필드 |
|---|---|
| 글 | `createdAt`, `views`, `likeCount` |
| 댓글 | `createdAt` |

없는 필드의 예외만 전역 handler에서 `400`으로 바꾸는 안은 택하지 않았다. 코드는 더 짧지만, 엔티티에 있는 필드는 계속 아무거나 정렬할 수 있게 남는다.

## 영향

- `foo`, `password`, `account.id`, `tags`, `content`는 두 목록 모두 `400`이고 허용 필드는 `200`인 것을 테스트로 확인했다.
- 정렬 기준을 새로 열려면 허용 목록에 추가해야 한다. 그때 그 열의 인덱스도 같이 판단한다.
- `views`·`likeCount` 정렬에는 인덱스가 없다. 글이 많을 때의 비용은 아직 측정하지 않았다.
