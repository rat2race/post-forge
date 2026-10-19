# ADR-009 게시판을 단일 모듈로 다시 짜고 부가 기능을 지운다

상태: **Accepted** (2026-10-19). 이 브랜치(`release/postforge`)에서 [ADR-001](./adr-001-use-redis-for-view-count.md), [ADR-002](./adr-002-refresh-token-rotation.md), [ADR-003](./adr-003-modular-monolith.md)을 대체한다. [ADR-008](./adr-008-switch-to-learning-platform.md)의 학습 플랫폼은 `release/postforge-study`에서 이어 간다.

## 배경

- 이 브랜치의 목표를 CRUD 게시판 하나로 좁혔다. 가장 단순한 구조로 구현하고, 실서버 부하 테스트로 기준 수치를 잰 뒤, 측정으로 확인된 병목만 고친다.
- 기존 코드는 Gradle 모듈 7개(`app`, `core`, `support`, `auth`, `board`, `ai`, `study`)였다. 모듈을 몇 개로 나누든 jar 하나, JVM 하나로 실행되므로 처리량과는 무관하다. 모듈 경계를 지키려고 둔 port·adapter·store 계층이 요청 하나를 여러 파일로 흩었다.
- Redis 조회수 버퍼, 좋아요 요청 제한, 로그인 시도 제한, refresh token 저장소는 측정 전에 가정한 부하에 맞춰 넣은 장치였다.

## 결정

- Gradle 모듈을 `app` 하나로 합치고, 기능 패키지(`auth`, `post`, `comment`, `like`, `common`)를 한 층으로 둔다. 요청은 Controller → Service → Repository로만 흐른다.
- Flyway 이력을 `V1__init.sql` 하나로 새로 시작한다. 이 브랜치는 새 DB에 배포한다.
- 조회수와 좋아요 수는 `UPDATE ... SET x = x + 1` 한 문장으로 바꾼다. 좋아요 행은 `INSERT ... ON CONFLICT DO NOTHING`이 실제로 넣었을 때만 수를 올린다.
- access token 하나만 쓴다(기본 12시간). 로그아웃은 클라이언트가 토큰을 버리는 것이다.

## 지운 것

| 대상 | 이유 |
|---|---|
| `study`, `ai` 모듈 | 학습 플랫폼은 `release/postforge-study`로 옮겼다 |
| `core`, `support` 모듈 | 단일 모듈에서는 모듈 간 계약이 필요 없다. 쓰는 것만 `common`으로 옮겼다 |
| 이메일 인증, OAuth, refresh token 교체, 프로필 수정, 관리자 권한 API | 게시판 기본 범위 밖이다. SMTP와 OAuth 앱 등록 같은 운영 부담이 따른다 |
| 태그 | 게시판 기본 범위 밖이다 |
| OpenAPI 문서, ArchUnit 테스트 | 모듈 경계 규칙이 사라졌다. API 정본은 [API 명세](../api/README.md) 하나다 |
| Redis(조회수 버퍼, 좋아요 요청 제한, 로그인 시도 제한, 토큰 저장) | 측정 전에 가정으로 넣은 장치다. 측정에서 필요가 확인되면 다시 넣는다 |
| 요청 로그 필터(requestId) | 요청마다 INFO 로그를 쓰면 부하 측정에 잡음이 된다. 지연 시간은 Actuator 지표로 본다 |
| CORS 설정 | 화면을 같은 출처에서 내보낸다 |
| 구조 문서(모듈 의존성, 요청 흐름, 인증 구조, Redis 전략, 스키마 소유권, ERD, 정책, 아키텍처 그림) | 설명하던 구조가 사라졌다. 스키마 정본은 `V1__init.sql`, API 정본은 API 명세다 |

## 검토한 대안

| 대안 | 판단 |
|---|---|
| 모듈 구조를 두고 기능만 덜어 낸다 | 처리량과 무관한 경계를 지키는 비용(port·adapter·ArchUnit)이 그대로 남는다 |
| Redis 조회수 버퍼를 유지한다 | 2026-04-09 실험에서 상세는 빨라졌지만 목록은 느려졌다([results.md](../performance/results.md)). 단순 UPDATE로 시작해 측정으로 필요를 확인한다 |

## 결과

- 토큰이 탈취되면 만료까지 막을 수 없다. 강제 로그아웃이 필요해지면 refresh token 교체를 다시 넣는다.
- 인기 글에서는 조회수·좋아요 수 UPDATE가 같은 행의 잠금을 기다린다. 이것을 측정 대상으로 삼는다.
- 로그인 시도 제한과 좋아요 남용 방지가 없다. 필요해지면 Cloudflare 속도 제한 규칙으로 코드 없이 건다.
