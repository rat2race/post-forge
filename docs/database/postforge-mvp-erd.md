# PostForge MVP ERD

> Current status: 현재 구현을 시각화한 derived document다.
> Table ownership의 기준은 [DB Schema Ownership](./schema-ownership.md)이고, 물리 schema의 기준은 `app/src/main/resources/db/migration/`의 Flyway SQL이다.

이 문서는 계정 표의 관계와 컬럼을 ERD 관점으로 보여준다. 학습(`study_*`) 표는 [DB Schema Ownership](./schema-ownership.md)에 있다. 게시판 표는 2026-10-19에 지웠다([ADR-009](../decisions/adr-009-simplify-learning-flow.md)).

## ERD

```mermaid
erDiagram
    ACCOUNTS ||--o{ ACCOUNT_ROLES : has

    ACCOUNTS {
        bigint id PK
        varchar username UK
        varchar password
        varchar email UK
        varchar nickname UK
        varchar provider
        varchar provider_id
        bigint version
        varchar status
        timestamp created_at
        timestamp updated_at
    }

    ACCOUNT_ROLES {
        bigint account_id FK
        varchar role
    }
```
