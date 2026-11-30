# ADR-018 글 엔티티에서 댓글 컬렉션을 없앤다

## 배경

`Post`는 댓글을 `@OneToMany` `Set`으로 들고 있었고, 댓글을 쓸 때 `post.addComment`로 그 집합에 넣었다.

- `Set`에 넣으려면 중복을 확인해야 해서, Hibernate는 댓글 하나를 쓸 때마다 그 글의 댓글을 전부 읽었다.
- 컬렉션에 `cascade = ALL`, `orphanRemoval`이 걸려 있어, 글을 지울 때도 Hibernate가 댓글을 전부 읽고 댓글마다 답글 컬렉션을 읽은 뒤 하나씩 DELETE했다. DB에는 이미 `comments.post_id`, `comments.parent_id`, `comment_like.comment_id`에 `ON DELETE CASCADE`가 있다.
- 컬렉션은 `addComment` 말고는 쓰는 곳이 없다. 댓글 목록과 개수는 `CommentRepository` 쿼리로 읽는다.
- 2026-11-30 실험(로컬 Testcontainers, 시간은 한 번씩 잰 값):

| 그 글의 댓글 수 | 댓글 쓰기: 읽은 엔티티 | 댓글 쓰기: 시간 | 글 삭제: SQL 수 | 글 삭제: 시간 |
|---:|---:|---:|---:|---:|
| 0 | 3 | 5ms | 7 | 12ms |
| 1,000 | 1,003 | 25ms | 1,008 | 158ms |
| 10,000 | 10,003 | 84ms | 10,017 | 1,003ms |

## 결정

`Post.comments`와 `addComment`를 없앤다. 댓글은 `Comment.post`(다대일)로만 글과 이어지고, 글을 지우면 DB의 `ON DELETE CASCADE`가 댓글·답글·댓글 좋아요를 지운다.

검토한 다른 방법:

- `Set`을 `List`로 바꾸기: 양방향 `List`는 넣을 때 컬렉션을 읽지 않아 댓글 쓰기는 가벼워진다. 하지만 글 삭제는 여전히 댓글을 전부 읽고 하나씩 지운다.
- 컬렉션을 두고 `cascade`만 빼기: 쓰는 곳이 없는 컬렉션이 남는다.

## 영향

- 같은 실험에서 댓글 수와 상관없이 댓글 쓰기는 엔티티 2개(계정·글)를 읽고, 글 삭제는 SQL 3번으로 끝났다. 댓글 10,000개인 글에서 댓글 쓰기는 84ms에서 2ms, 글 삭제는 1,003ms에서 115ms가 됐다.
- 글을 지울 때 Hibernate는 그 글의 댓글을 모른다. 같은 트랜잭션에서 댓글 엔티티를 읽어 둔 채 글을 지우면, 영속성 컨텍스트에는 DB에서 지워진 댓글이 남는다. 지금의 글 삭제는 댓글을 읽지 않는다.
- 적용 전후 응답 시간은 [실행 기록](../performance/runs/20261130-105400-pf-target-nickname-comment-login/run-summary.md)에 있다. 댓글 1만 개인 글에서 댓글 쓰기 p50이 27.8·29.0ms에서 10.4·10.2ms로, 글 삭제 중앙값이 630·635ms에서 119·119ms로 줄었다.
