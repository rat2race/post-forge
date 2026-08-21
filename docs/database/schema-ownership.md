# DB Schema Ownership

이 문서는 PostForge modular monolith에서 DB와 준영속 저장소를 어느 모듈이 소유하는지 선언한다.
모듈 그래프와 기능 책임은 [Module Dependency Policy](../architecture/module-dependencies.md)에 둔다.

## Source Of Truth Hierarchy

1. production 물리 schema와 적용 순서: `app/src/main/resources/db/migration/`의 Flyway SQL
2. table·key·resource owner: 이 문서
3. application mapping: JPA entity, JDBC initializer, Spring AI initializer. 위 두 기준과 일치해야 하며 독립적인 정본이 아니다.
4. 시각화: [PostForge MVP ERD](./postforge-mvp-erd.md)와 DBML. 위 기준에서 파생한다.

## Ownership Rules

- 하나의 table은 하나의 owning module만 갖는다.
- owning module만 해당 table의 entity/repository/write policy를 변경한다.
- 다른 module이 owning module의 table을 직접 읽거나 쓰면 안 된다. 필요한 경우 `core` port, API, message contract로 우회한다.
- table/column/index/constraint를 바꾸면 같은 변경에서 이 문서를 갱신한다.
- destructive change는 PR/release note 또는 별도 SQL artifact에 rollback/compatibility note를 남긴다.
- 운영 적용은 Flyway runtime migration을 기본 경로로 사용한다.

## Relational Tables

아래 표는 현재 구현의 owner 기준이다. "Target Schema Candidates"는 실제 migration이나 mapping이 생기기 전까지 운영 schema가 아니다.

| Owner | Table | Source | Notes |
| --- | --- | --- | --- |
| `auth` | `accounts` | `auth/account/domain/Account.java` | 계정 identity, OAuth provider identity, account fields, optimistic lock version |
| `auth` | `account_roles` | `Account.roles` `@CollectionTable` | account role set; `accounts` lifecycle에 종속 |
| `board` | `posts` | `board/post/domain/Post.java` | 게시글 본문, summary/tags/category/board_category/publish_origin, 조회수, like count, 작성자 account id와 nickname snapshot |
| `board` | `post_tags` | `Post.tags` `@CollectionTable` | 게시글 tag collection; `posts` lifecycle에 종속 |
| `board` | `comments` | `board/comment/domain/Comment.java` | 댓글/대댓글 tree; 작성자는 `accounts.id` 값을 `account_id` scalar로 보관 |
| `board` | `post_like` | `board/like/domain/PostLike.java` | 게시글 좋아요 uniqueness: `(post_id, account_id)` |
| `board` | `comment_like` | `board/like/domain/CommentLike.java` | 댓글 좋아요 uniqueness: `(comment_id, account_id)` |
| `board` | `post_file` | `board/file/domain/PostFile.java` | S3 object metadata and post attachment relation |
| `board` | `post_reference_links` | `board/post/domain/PostReferenceLink.java` | 출시 뉴스 source evidence, canonical URL duplicate anchor, publish_origin snapshot, keyword daily-cap metadata |
| `ingest` | `tracked_keywords` | `ingest/news/domain/TrackedKeyword.java` | 출시 뉴스 스케줄 대상 키워드와 display policy, 수집 분야(category, 게시글 board_category로 전달) |
| `ai` | `vector_store` | Spring AI PgVector default | RAG document embeddings |

## Target Schema Candidates

다음 테이블은 "공개 뉴스 아카이브 + 분야별 구독·데일리 요약 게시+메일" 방향을 위한 설계 후보이다. 근거는 [ADR-005](../decisions/adr-005-subscription-information-service.md)에 둔다. 데일리 요약 **게시**는 별도 테이블 없이 `posts`(category `DAILY_DIGEST`)를 재사용해 이미 구현됐고, 아래 후보는 구독·메일 발송에만 해당한다.
구현 시에는 같은 변경에서 JPA entity/JDBC initializer, 필요한 schema review artifact, 이 ownership 문서를 함께 갱신한다.

| Owner | Table | Planned Source | Notes |
| --- | --- | --- | --- |
| `board` 또는 신규 하위 패키지 | `digest_subscriptions` | 분야별 구독 | 사용자별 구독 분야(board category)와 활성 상태 |
| 같은 곳 | `digest_deliveries` | 발송 멱등·재시도 | `UNIQUE (subscription_id, digest_date)`, 발송 성공 시 `sent_at` 기록 — 아웃박스 역할 |

기능 책임을 이 표에서 다시 정의하지 않는다. 현재 모듈 책임은 [Module Dependency Policy](../architecture/module-dependencies.md#모듈-책임)를 따른다.

## Non-Relational Storage

| Owner | Key/Resource | Source | Notes |
| --- | --- | --- | --- |
| `auth` | `refresh_token:*` | `auth/token/infrastructure/redis/RefreshTokenRepository.java` | refresh token state |
| `auth` | `email_verify_token:*`, `email_verified:*` | `auth/email/infrastructure/redis/RedisEmailVerificationStore.java` | email verification token/state |
| `auth` | `email_verify_send:cooldown:email:*`, `email_verify_send:rate:email:*`, `email_verify_send:lock:email:*` | `auth/email/infrastructure/redis/RedisEmailVerificationRequestStore.java` | email verification request cooldown/rate/lock guard |
| `auth` | `oauth2_code:*` | `auth/oauth/infrastructure/redis/RedisOAuth2CodeStore.java` | short-lived OAuth exchange code |
| `auth` | `auth:login:rate:user:*`, `auth:login:rate:ip:*`, `auth:login:fail:*`, `auth:login:lock:*` | `auth/login/infrastructure/redis/RedisLoginAttemptLimiter.java` | login abuse guard |
| `board` | `post:views:*`, `post:viewed:*`, view dirty/processing keys | `board/view/infrastructure/redis/ViewCountRedisKeys.java` | view count cache, dedupe, sync queue |
| `board` | `like:cooldown:*`, `like:rate:*` | `board/like/infrastructure/redis/LikeRequestRedisRepository.java` | like abuse guard |
| `board` | S3 bucket objects | `board/file/infrastructure/storage/S3FileStorageAdapter.java` | `post_file` stores metadata; object lifecycle belongs to board file domain |

## PgVector Decision

Current runtime:
- `ai` creates the Spring AI `PgVectorStore` bean and owns OpenAI embedding configuration for RAG document search.
- `ingest` currently depends only on the Spring AI `VectorStore` API and writes documents through that API.
- `app` config enables Spring AI PgVector schema initialization for the `ai` `vector_store` table.

Decision:
- The Spring AI PgVector table, `vector_store`, is owned by `ai`/RAG.
- `ingest` may submit documents during the current monolith phase, but it does not own PgVector schema, index, dimensions, or embedding model decisions.
- When splitting services later, move document-write orchestration behind an AI/RAG API or message contract instead of letting ingest write the vector table directly.

## 마이그레이션 규칙

런타임 마이그레이션은 `app/src/main/resources/db/migration/`의 `VNNNN__description.sql`에 둔다.
신규 빈 DB는 `V0000` baseline부터 실행하고, production-like 환경은 Flyway 적용 후 Hibernate `validate`로 mapping 불일치를 잡는다.
로컬 개발은 기존 DB를 자동 편입하지 않기 위해 Flyway를 기본 비활성화하고 필요할 때만 켠다.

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
3. 로컬에서 Flyway를 확인한다.

```bash
SPRING_FLYWAY_ENABLED=true ./gradlew :app:bootRun
```


### 기존 DB 최초 편입

기존 non-empty DB를 편입하는 1회성 실행에서만 `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`와
`SPRING_FLYWAY_BASELINE_VERSION=0`을 사용한다. 편입 전에는 기존 schema가 `V0000`과 호환되는지 rehearsal하고,
완료 후 `baseline-on-migrate`를 다시 `false`로 돌린다.
