# DB Schema Ownership

이 문서는 PostForge modular monolith에서 DB와 준영속 저장소를 어느 모듈이 소유하는지 선언한다.

## Source Of Truth Hierarchy

1. production 물리 schema와 적용 순서: `app/src/main/resources/db/migration/`의 Flyway SQL
2. table·key·resource owner: 이 문서
3. application mapping: JPA entity. 위 두 기준과 일치해야 하며 독립적인 정본이 아니다.
4. 시각화: [PostForge MVP ERD](./postforge-mvp-erd.md). 위 기준에서 파생한다.

## Ownership Rules

- 하나의 table은 하나의 owning module만 갖는다.
- owning module만 해당 table의 entity/repository/write policy를 변경한다.
- 다른 module이 owning module의 table을 직접 읽거나 쓰면 안 된다. 필요한 경우 `core` port, API, message contract로 우회한다.
- table/column/index/constraint를 바꾸면 같은 변경에서 이 문서를 갱신한다.
- destructive change는 PR/release note 또는 별도 SQL artifact에 rollback/compatibility note를 남긴다.
- 운영 적용은 Flyway runtime migration을 기본 경로로 사용한다.

## Relational Tables

아래 표는 현재 구현의 owner 기준이다.

| Owner | Table | Source | Notes |
| --- | --- | --- | --- |
| `auth` | `accounts` | `auth/account/domain/Account.java` | 계정 identity, OAuth provider identity, account fields, optimistic lock version |
| `auth` | `account_roles` | `Account.roles` `@CollectionTable` | account role set; `accounts` lifecycle에 종속 |
| `board` | `posts` | `board/post/domain/Post.java` | 게시글 본문, tags, 조회수, like count, 작성자 account id와 nickname snapshot |
| `board` | `post_tags` | `Post.tags` `@CollectionTable` | 게시글 tag collection; `posts` lifecycle에 종속 |
| `board` | `comments` | `board/comment/domain/Comment.java` | 댓글/대댓글 tree; 작성자는 `accounts.id` 값을 `account_id` scalar로 보관 |
| `board` | `post_like` | `board/like/domain/PostLike.java` | 게시글 좋아요 uniqueness: `(post_id, account_id)` |
| `board` | `comment_like` | `board/like/domain/CommentLike.java` | 댓글 좋아요 uniqueness: `(comment_id, account_id)` |
| `board` | `post_view_offsets` | `board/view/infrastructure/persistence/ViewOffsetJdbcRepository.java` | 조회 이벤트 소비자의 파티션별 다음 오프셋. `posts.views` UPDATE와 같은 트랜잭션에 쓴다(ADR-020). JPA entity 없이 `JdbcTemplate`으로만 쓴다 |

## Non-Relational Storage

| Owner | Key/Resource | Source | Notes |
| --- | --- | --- | --- |
| `auth` | `refresh_token:*` | `auth/token/infrastructure/redis/RefreshTokenRepository.java` | refresh token state |
| `auth` | `email_verify_token:*`, `email_verified:*` | `auth/email/infrastructure/redis/RedisEmailVerificationStore.java` | email verification token/state |
| `auth` | `email_verify_send:cooldown:email:*`, `email_verify_send:rate:email:*`, `email_verify_send:lock:email:*` | `auth/email/infrastructure/redis/RedisEmailVerificationRequestStore.java` | email verification request cooldown/rate/lock guard |
| `auth` | `oauth2_code:*` | `auth/oauth/infrastructure/redis/RedisOAuth2CodeStore.java` | short-lived OAuth exchange code |
| `auth` | `auth:login:rate:user:*`, `auth:login:rate:ip:*`, `auth:login:fail:*`, `auth:login:lock:*` | `auth/login/infrastructure/redis/RedisLoginAttemptLimiter.java` | login abuse guard |
| `board` | `post:viewed:*` | `board/view/infrastructure/redis/ViewCountRedisKeys.java` | 24h per-account view dedupe guard |
| `board` | Kafka topic `post-viewed`, consumer group `board-view-count` | `board/view/infrastructure/kafka/PostViewedKafkaPublisher.java`, `PostViewedListener.java` | view event keyed by post id; consumer adds to `posts.views` and skips redelivered offsets via `post_view_offsets` |
| `board` | `like:cooldown:*`, `like:rate:*` | `board/like/infrastructure/redis/LikeRequestRedisRepository.java` | like abuse guard |

## 마이그레이션 규칙

런타임 마이그레이션은 `app/src/main/resources/db/migration/`의 `VNNNN__description.sql`에 둔다.
현재 이력은 `V0000`(baseline)과 `V0001`(학습 표 삭제)이다. 이후 스키마 변경은 `V0002`부터 순번으로 쌓는다. 단독 개발이라 브랜치 사이 번호 충돌을 따로 막지 않는다. 신규 빈 DB는 `V0000` baseline부터 실행하고, production-like 환경은 Flyway 적용 후 Hibernate `validate`로 mapping 불일치를 잡는다.
로컬 개발도 `application.yml` 기준으로 Flyway가 기본 활성화되고 Hibernate는 `validate`를 사용한다. 테스트도 Testcontainers로 compose·운영과 같은 PostgreSQL 이미지를 띄워 Flyway 이력을 적용하고 `validate`로 대조한다. 기존 non-empty DB 편입만 아래의 1회성 baseline 절차를 따른다.

각 migration은 primary owner 하나를 갖고 다음 header에 호환성, rollback, 검증 방법을 남긴다.

```sql
-- Owner:
-- Purpose:
-- Tables:
-- Compatibility:
-- Rollback:
-- Verification:
```

### Flyway 사용 런북

1. 다음 migration 번호의 파일을 만들고 header와 SQL을 작성한다.
2. table/column/index/constraint 또는 owner가 바뀌면 같은 변경에서 이 문서를 갱신한다.
3. 로컬에서 애플리케이션을 실행해 Flyway 적용과 Hibernate `validate`를 확인한다. `SPRING_FLYWAY_ENABLED=true`는 기본값이라 보통 생략할 수 있다.

```bash
./gradlew :app:bootRun
```


### 기존 DB 최초 편입

기존 non-empty DB를 편입하는 1회성 실행에서만 `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`와
`SPRING_FLYWAY_BASELINE_VERSION=0`을 사용한다. 편입 전에는 기존 schema가 `V0000`과 호환되는지 rehearsal하고,
완료 후 `baseline-on-migrate`를 다시 `false`로 돌린다.
