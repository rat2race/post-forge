# PostForge

CRUD 게시판 백엔드. 가장 단순한 구조로 구현하고, 실서버 부하 테스트로 찾은 병목만 하나씩 고친다. 구현·측정·트러블슈팅 과정은 기술 블로그 글로 남긴다.

학습 플랫폼은 `release/postforge-study` 브랜치에서 따로 진행한다. 지운 기능과 단일 모듈로 바꾼 근거는 [ADR-009](./docs/decisions/adr-009-single-module-board.md)에 있다.

## 구조

Gradle 모듈 하나(`app`)에 기능 패키지를 한 층으로 둔다. 요청은 Controller → Service → Repository로만 흐른다. 패키지 목록은 [CLAUDE.md](./CLAUDE.md), endpoint는 [API 명세](./docs/api/README.md), 스키마는 `app/src/main/resources/db/migration/V1__init.sql`에 있다.

## Tech Stack

| 영역 | 기술 |
| --- | --- |
| Runtime | Java 21, Spring Boot 3.5.14, Gradle 8.14.3 |
| Data | PostgreSQL 18, Spring Data JPA, Flyway |
| Security | Spring Security, JWT(access token 하나) |
| Test | JUnit 5, Spring Boot Test, Testcontainers |
| Operations | Docker Compose, GitHub Actions, Actuator Prometheus, Grafana, k6 |

## Local Run

필수 도구는 Java 21+, Docker다.

설정은 세 층이다. `application.yml`은 공통이고, `application-local.yml`·`application-prod.yml`에는 DB 주소처럼 환경마다 다른 값만 둔다. 프로필을 지정하지 않으면 `local`이다.

| | local | prod |
| --- | --- | --- |
| 프로필 설정 | `application-local.yml` (커밋) | `application-prod.yml` (커밋 안 함, 배포 호스트에서 마운트) |
| 환경변수 | `.env.local` (커밋 안 함) | `.env` (커밋 안 함) |
| compose | `docker-compose.local.yml` (커밋) | `docker-compose.prod.yml` (커밋 안 함) |

[`.env.example`](./.env.example)은 필요한 변수명만 값 없이 나열한다.

```bash
cp .env.example .env.local                                               # 값 채우기
docker compose --env-file .env.local -f docker-compose.local.yml up -d   # PostgreSQL
./gradlew :app:bootRun                                                   # 프로필 local
```

첫 부팅 때 Flyway가 `V1__init.sql`로 스키마를 만들고, Hibernate는 `validate`로 엔티티와 스키마가 맞는지만 본다. 옛 이력(`V0000`)이 적용된 DB에는 뜨지 않으니 새 DB를 쓴다. 화면은 `http://localhost:8080/`이다.

## Test

```bash
./gradlew test
```

테스트는 Testcontainers로 운영과 같은 PostgreSQL 이미지(`pgvector/pgvector:0.8.2-pg18-trixie`)를 띄우므로 Docker가 필요하다.

## Docker And Deployment

`release/postforge` push와 PR은 테스트만 돌린다. Actions의 APP-CI를 `workflow_dispatch`로 실행하면 테스트 뒤 layered jar 기반 이미지를 만들어 Docker Hub에 `latest`와 commit SHA tag로 게시한다. `Dockerfile.runtime`은 non-root 사용자로 실행한다.
