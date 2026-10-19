# Redis 사용 범위

Redis에는 인증 보호와 token처럼 잃어도 복구할 수 있는 보조 상태만 둔다. key 이름과 소유 모듈은 [DB Schema Ownership](../database/schema-ownership.md#non-relational-storage)이 정본이고, 장애 시 처리는 [요청 흐름 Auth](./flows.md#auth)를 따른다.

| 용도 | 소유 |
| --- | --- |
| refresh token | `auth` |
| 이메일 인증 token·인증 완료 표시·발송 제한 | `auth` |
| 로그인 시도 제한 | `auth` |
| OAuth2 일회성 교환 code | `auth` |

게시판의 조회수 버퍼와 좋아요 보호는 게시판과 함께 `release/postforge`의 기술 블로그로 옮겼다([ADR-009](../decisions/adr-009-simplify-learning-flow.md)). 조회수 버퍼를 고른 이유는 [ADR-001](../decisions/adr-001-use-redis-for-view-count.md)에 남아 있다.
