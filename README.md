# PostForge

> 사용자가 올린 자료로 학습하는 서비스 — 근거 문장이 자료에 그대로 있는 문제를 만든다

PostForge는 사용자가 올린 자료(파일·텍스트)에서 근거 문장이 그대로 있는 문제를 만드는 학습 서비스의 백엔드입니다.
LLM은 자료를 올릴 때 문제 초안을 만들 때만 부르고 채점하지 않습니다. 전환 근거와 원칙은 [ADR-008](./docs/decisions/adr-008-switch-to-learning-platform.md)과 [ADR-009](./docs/decisions/adr-009-simplify-learning-flow.md)에 있습니다.

## 핵심 기능

| 영역 | 현재 구현 |
| --- | --- |
| 학습 | 정답 용어 문제(LLM 초안 중 정답 용어와 근거 문장이 자료에 그대로 있는 것만 남김), 파일(PDF·HWP·HWPX·TXT·MD)·텍스트 업로드 (`/`), 풀기·채점(정답 용어 비교, LLM 없음) |
| 인증 | JWT, Redis refresh token rotation, OAuth2, 이메일 인증, 로그인 보호 |
| AI | Spring AI, OpenAI-compatible LLM(로컬은 Ollama `qwen3:8b`). 문제 초안만 만들고 채점하지 않는다 |
| 운영 기반 | Flyway baseline, Docker layered jar, requestId 로그, Prometheus/Grafana |

뉴스 수집·자동 게시·데일리 종합, 그 시절의 초안 생성기·RAG 채팅·문서 적재·첨부파일은 ADR-008에 따라 지웠습니다. 빈 페이지 정리·가르치기·꼬리질문·직접 만든 문제·기록·잔디·규칙 문제·간격 반복은 ADR-009에 따라 지웠습니다. 게시판(게시글·댓글·좋아요·조회수)은 `release/postforge`의 기술 블로그로 옮겼습니다(ADR-009).

## Architecture

![PostForge Architecture](./docs/images/PostForge_Architecture_v4.png)

다이어그램 원본은 [PostForge_Architecture_v4.svg](./docs/images/PostForge_Architecture_v4.svg)다. 그림은 ADR-008 전환 전 뉴스 자동 게시 시절의 구조다.

6개 Gradle 모듈로 구성된 DDD-lite 모듈러 모놀리스입니다.

- `app`: 실행 조립과 route/security/OpenAPI 정책
- `core`: 모듈 간 port, DTO, 오류 및 principal 계약
- `support`: Redis, JPA auditing, 요청 로깅, 공통 MVC 예외 응답
- `auth`, `ai`, `study`: 기능별 소유권

기능 모듈은 서로의 구현 대신 port 또는 공개 application API를 사용하고, 의존성 방향은
`ModuleBoundaryTest`로 검증합니다.

- [모듈 책임과 의존 방향](./docs/architecture/module-dependencies.md)
- [모듈별 요청 처리 흐름](./docs/architecture/flows.md)
- [모듈러 모놀리스 선택과 MSA 전환 경로](./docs/decisions/adr-003-modular-monolith.md)
- [관측 스택 선택과 대안 비교](./docs/decisions/adr-006-observability-stack.md)

## Tech Stack

| 영역 | 기술 |
| --- | --- |
| Runtime | Java 21, Spring Boot 4.1.1, Gradle 8.14.3 |
| Data | PostgreSQL, Redis, Spring Data JPA, Flyway |
| Security | Spring Security, JWT, OAuth2, Gmail SMTP |
| AI | Spring AI 2.0.1(OpenAI Java SDK), OpenAI-compatible API |
| API | Spring MVC, SpringDoc OpenAPI |
| 파일 변환 | PDFBox 3.0.8, hwplib 1.1.11, hwpxlib 1.0.9. 별도 JVM 프로세스(힙 256MB, 30초)에서 실행 |
| Test | JUnit 5, Spring Boot Test, ArchUnit |
| Operations | Docker Compose, GitHub Actions, Prometheus, Grafana, MDC requestId logging |

## Data And API

테이블·Redis key 소유권은 [DB Schema Ownership](./docs/database/schema-ownership.md)이 정본입니다.
관계 시각화는 [MVP ERD](./docs/database/postforge-mvp-erd.md)를 봅니다.

신규 DB는 Flyway `db/migration`의 `V0000__baseline_schema.sql` baseline과 그 뒤 순번 파일(`V0001`~)로 만듭니다. 2026-09-30 이력을 리셋했고([ADR-007](./docs/decisions/adr-007-remove-naver-news-source.md)), 2026-10-02 뉴스 퇴역 끝에 학습 표를 합쳐 동결했습니다([ADR-008](./docs/decisions/adr-008-switch-to-learning-platform.md)). 2026-10-19 `V0001`·`V0002`가 단순 흐름에 없는 학습 표·열과 게시판 표를 지웠고, `V0003`~`V0006`이 본문 text 전환과 변환 메모, 정답 용어, 풀기 상태, 업로드 기록을 더했습니다([ADR-009](./docs/decisions/adr-009-simplify-learning-flow.md)).
옛 이력이 적용된 DB는 고쳐 쓰지 않고 DB를 지우고 다시 만듭니다. 로컬은 `docker exec postforge-db sh -c 'psql -U "$POSTGRES_USER" -d postgres -c "drop database postforge" -c "create database postforge"'` 뒤 재기동, 데모 계정은 `scripts/local-demo-seed.sql`로 다시 넣습니다.
모든 프로필은 `ddl-auto=validate`로 entity와 schema의 일치만 검증합니다.

Endpoint, DTO, status, 인증 조건의 정본은 [API 명세](./docs/api/README.md)입니다.
관리자 권한은 기존 ADMIN이 `PUT /api/admin/accounts/{accountId}/roles/admin`으로 다른 활성 계정에 부여할 수 있습니다.
최초 ADMIN은 DB에서 지정해야 하며, 승격된 계정은 다시 로그인하거나 토큰을 재발급받아야 합니다.
실행 중에는 [Swagger UI](http://localhost:8080/swagger-ui.html)에서 현재 OpenAPI schema를 확인할 수 있습니다.

## Local Run

필수 도구는 Java 21+, Docker Compose, [Ollama](https://ollama.com)입니다.

설정은 세 층입니다. `application.yml`은 공통이고, `application-local.yml`·`application-prod.yml`에는 환경마다 값이
달라야 하는 항목(DB·Redis 호스트, LLM 주소·모델 기본값, 메일 서버, 프록시 헤더)만 둡니다. 프로필을 지정하지 않으면
`local`이며, 운영은 `SPRING_PROFILES_ACTIVE=prod`로 바꿉니다.

| | local | prod |
| --- | --- | --- |
| 프로필 설정 | `application-local.yml` (커밋) | `application-prod.yml` (커밋 안 함, 배포 호스트에서 컨테이너에 마운트) |
| 환경변수 | `.env.local` (커밋 안 함) | `.env` (커밋 안 함, compose `env_file`) |
| compose | `docker-compose.local.yml` (커밋) | `docker-compose.prod.yml` (커밋 안 함) |

[`.env.example`](./.env.example)은 두 환경에서 쓰는 변수명만 값 없이 나열합니다. 로컬은 주소·DB 계정·JWT·소셜 로그인·
모니터링 값만 채우면 됩니다. LLM 주소·모델, Redis 호스트·포트, CORS 허용 origin은 설정 기본값(Ollama `localhost:11434`의
`qwen3:8b`, Redis `localhost:6379`, CORS는 `APP_FRONTEND_BASE_URL` 값)을 쓰므로 복사한 `.env.local`에서 `LLM_GATEWAY_BASE_URL`·
`LLM_CHAT_MODEL`·`REDIS_HOST`·`REDIS_PORT`·`APP_CORS_ALLOWED_ORIGINS` 줄을 지웁니다. `KEY=`처럼 값 없이 남기면 빈 문자열이
기본값을 덮어 기동에 실패합니다. 메일 서버는 `application-local.yml`에 Mailpit `localhost:1025`로 고정돼 있어 `GMAIL_*`은
비워 둬도 됩니다.

```bash
cp .env.example .env.local                                               # 값 채우기
ollama pull qwen3:8b
docker compose --env-file .env.local -f docker-compose.local.yml up -d   # PostgreSQL, Redis, Mailpit
./gradlew :app:bootRun                                                   # 프로필 local, 루트의 .env.local 을 읽음
```

첫 부팅 시 Flyway가 `db/migration`의 baseline(V0000)부터 적용해 스키마를 만들고, Hibernate는 `validate`로
엔티티와 스키마가 일치하는지만 검사합니다. 부팅 확인은 `curl localhost:8080/actuator/health`.
인증 메일은 실제로 발송되지 않고 [Mailpit](http://localhost:8025)에 쌓입니다. 데모 계정은 `scripts/local-demo-seed.sql`로 넣습니다.

가입은 화면의 "가입" 창에서 한다. 인증 메일의 링크는 `{APP_FRONTEND_BASE_URL}/verify-email.html?token=…`이고, 이 화면이 `GET /api/auth/email/verify`로 토큰을 확인한다. 학습 화면과 API가 같은 앱이므로 `APP_FRONTEND_BASE_URL`은 이 앱의 주소로 둔다.

LLM은 로컬에서 Ollama를 직접 호출하고 운영에서는 OpenAI-compatible gateway를 거칩니다. 두 환경 모두 공용 주소
`LLM_GATEWAY_BASE_URL`/`LLM_GATEWAY_TOKEN`과, 그보다 우선하는 개별 주소 `LLM_CHAT_BASE_URL`/`LLM_CHAT_API_KEY`로
덮어쓸 수 있습니다. 주소에는 호스트만 넣고, OpenAI SDK가 쓰는 `/v1` 경로는 설정이 붙입니다. 운영은 기본값이 없어 `LLM_GATEWAY_BASE_URL`, `LLM_CHAT_MODEL`이 빠지면 기동에 실패합니다.

```text
local: PostForge app -> Ollama(localhost:11434) -> qwen3:8b
prod:  PostForge app -> OpenAI-compatible LLM gateway -> Ollama -> qwen3:8b
```

운영 배포 호스트에는 `docker-compose.prod.yml`, `.env`, `application-prod.yml`을 같은 디렉터리에 둡니다. compose가
`application-prod.yml`을 `/app/config/`에 마운트하므로 이미지를 다시 만들지 않고 설정을 바꿀 수 있습니다.
`.env`는 예제가 바뀌어도 자동 갱신되지 않으므로 배포 시 새 항목만 병합하고 기존 비밀키는 유지합니다.
두 파일을 바꾼 뒤에는 앱 컨테이너를 재생성해야 반영됩니다.

## Test

```bash
# 전체 테스트
./gradlew test

# 태그 제외(쉼표로 여러 개). CI는 eval만 빼지만 지금 eval 태그 테스트는 없어 integration·persistence까지 모두 돈다
./gradlew test -PexcludeTags=integration,persistence

# 실행 jar 생성
./gradlew :app:bootJar -PexcludeTags=integration
```

테스트는 Testcontainers로 운영과 같은 PostgreSQL 이미지(`pgvector/pgvector:0.8.2-pg18-trixie`)를 띄워 Flyway `db/migration` 전체를 적용하고 `ddl-auto=validate`로 엔티티와 대조하므로 Docker가 필요합니다. 2026-10-02 로컬 기준 전체 테스트 426개가 H2일 때 37초, PostgreSQL 컨테이너로 51초 걸렸습니다.

이 저장소에는 현재 전용 부하 테스트 runner가 없습니다. 과거 k6/Bruno/Grafana/API smoke 산출물은
[성능 리포트](./docs/performance/README.md)에 historical evidence로 보관합니다.

## Docker And Deployment

이미지 빌드·게시는 수동 실행만 합니다. `release/postforge`에서 Actions의 APP-CI를 `workflow_dispatch`로 실행하면
테스트 성공 후 Spring Boot layered jar 기반 runtime image를 만들어 Docker Hub에 `latest`와 commit SHA tag로 게시합니다.
`release/postforge` push와 PR은 테스트만 돌리고 이미지를 만들지 않습니다. `Dockerfile.runtime`은 non-root 사용자로 실행하며
dependency와 application layer를 분리해 registry cache 효율을 높입니다.

```text
workflow_dispatch (release/postforge)
-> ./gradlew check -PexcludeTags=eval
-> ./gradlew :app:bootJar
-> Dockerfile.runtime
-> Docker Hub latest + commit SHA
```

파일 변환은 PDF·HWP·HWPX 업로드 하나마다 별도 JVM(`-Xmx256m`)을 잠깐 띄운다. 앱 컨테이너 메모리에는 앱 힙(`MaxRAMPercentage=75`) 밖으로 400MB 정도 여유를 둔다. 여유가 없으면 변환 중에 컨테이너가 메모리 제한에 걸린다.

학습 앱은 `release/postforge`의 기술 블로그 앱과 DB를 따로 쓴다. `V0002`가 게시판 표를 지우므로 같은 DB를 쓰면 블로그 데이터가 사라진다. 운영 `APP_FRONTEND_BASE_URL`은 학습 앱 주소여야 인증 메일 링크가 열린다.

## 문서

| 문서 | 설명 |
| --- | --- |
| [전체 문서 안내](./docs/README.md) | 정본 경계, 읽는 순서, 전체 분류 |
| [API 명세](./docs/api/README.md) | 모듈별 endpoint, DTO, status, 인증 조건 |
| [모듈 의존성](./docs/architecture/module-dependencies.md) | 모듈 책임과 dependency policy |
| [DB Schema Ownership](./docs/database/schema-ownership.md) | DB/Redis 소유권과 migration 규칙 |
| [성능 리포트](./docs/performance/README.md) | 현재 검증 표면과 historical evidence 구분 |

## License

No license file is currently included. Reuse and distribution are controlled by the repository owner.

