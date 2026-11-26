# ADR-004 글·댓글 수정은 바뀐 열만 UPDATE

## 배경

`posts.like_count`·`posts.views`와 `comments.like_count`는 엔티티를 거치지 않고 한 문장 UPDATE로 바뀐다. 좋아요는 `like_count = like_count + :delta`, 조회수는 Kafka 소비자가 실행하는 `views = views + :delta`다([ADR-017](./adr-017-kafka-view-count.md)).

그런데 글·댓글 수정은 엔티티를 읽어 제목·본문만 바꾸고 저장한다. Hibernate는 기본으로 모든 열을 SET에 넣기 때문에, 읽은 시점의 `like_count`·`views`가 수정 UPDATE에 같이 실려 나간다. 읽기와 저장 사이에 눌린 좋아요와 동기화된 조회수가 옛 값으로 돌아간다.

- 2026-11-06 실기동 점검: 글 수정 6스레드 8,979회와 12계정 좋아요·취소 6회전을 섞은 뒤 `like_count = -4`, 실제 `post_like` 행은 12개였다.
- 목록의 좋아요순·조회수순 정렬이 이 두 열을 읽으므로 정렬 순서가 어긋난다. 응답의 `likeCount`는 `post_like`를 세고 `views`는 Redis를 읽어 숫자 자체는 맞게 보였다. 2026-11-26부터 응답의 `views`도 이 열을 읽는다.

## 결정

`Post`와 `Comment`에 `@DynamicUpdate`를 붙인다. 수정 UPDATE의 SET에는 실제로 바뀐 열만 들어간다.

검토한 다른 방법:

- 카운터 열에 `updatable = false`: 엔티티 UPDATE에서 빠지는 것은 같다. 다만 `Post.updateViews`처럼 엔티티로 값을 바꾸는 코드가 조용히 무시되는 열이 생긴다.
- `@Version` 낙관적 잠금: 좋아요를 누를 때마다 글 수정이 충돌로 실패한다. 서로 다른 열을 바꾸는 요청끼리 막을 이유가 없다.

## 영향

- 수정 중 눌린 좋아요와 동기화된 조회수가 보존된다. 수정 전 값을 읽어 둔 트랜잭션이 `like_count = 5, views = 7`로 바뀐 행을 저장해도 두 값이 그대로인 것을 테스트로 확인했다(수정 전 코드는 0으로 되돌렸다).
- UPDATE 문이 바뀐 열 조합마다 달라져 Hibernate가 문장을 매번 만든다. 글 수정은 열 3개 안에서만 바뀌므로 조합 수가 작다.
- 같은 글을 동시에 수정하면 여전히 마지막 저장이 이긴다. 이 결정은 카운터 열만 다룬다.
