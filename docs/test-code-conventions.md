# 테스트 코드 규약

이 문서는 PostForge에서 테스트 코드를 작성하고 리뷰할 때의 기준을 정의한다. Toss Tech의 [가치있는 테스트를 위한 전략과 구현](https://toss.tech/article/test-strategy-server)을 참고하되, 현재 저장소의 Java 21, Spring Boot, JUnit 5, Mockito, Gradle 멀티모듈 구조에 맞춰 적용한다.

## 목표

테스트는 모든 코드를 빠짐없이 덮기 위한 수단이 아니라, 변경이 잦고 장애 비용이 큰 핵심 동작을 안정적으로 보호하기 위한 개발 자산이다. 테스트가 비즈니스 규칙, API 계약, 보안/설정, 영속성 제약, 주요 사용자 여정을 문서처럼 설명하고 회귀를 빠르게 잡아낼 때 작성 가치가 있다.

## 기본 원칙

### 가치 있는 테스트를 먼저 작성한다

다음에 해당하는 코드는 우선 테스트한다.

- 회원가입, 로그인, 토큰 재발급, 계정 수정처럼 사용자와 보안에 직접 닿는 핵심 기능
- 게시글, 댓글, 좋아요처럼 MVP의 주요 사용자 여정
- 도메인 정책, 권한, 유효성, 중복 방지, 데이터 무결성 제약
- 보안 설정, CORS, 예외 응답, JPA auditing처럼 잘못되면 서버 동작 전체에 영향을 주는 설정
- 리팩터링이나 버전 업그레이드 때 깨지기 쉬운 직렬화, 쿠키, JWT, API 응답 계약

반대로 수명이 짧고 수동 검증이 더 싸거나, 구현 세부사항만 검증해서 유지보수 비용이 더 큰 테스트는 작성하지 않는다.

### FIRST를 지킨다

- Fast: 자주 실행할 수 있어야 한다. Spring context를 띄우는 테스트는 필요한 경우에만 사용한다.
- Independent: 테스트 간 실행 순서에 의존하지 않는다.
- Repeatable: 현재 시각, 난수, 외부 네트워크, 로컬 환경에 따라 결과가 바뀌지 않아야 한다.
- Self-validating: 로그나 수동 확인 없이 assertion으로 성공/실패가 결정되어야 한다.
- Timely: 기능을 추가하거나 버그를 수정할 때 같은 변경 단위에서 테스트를 추가한다.

### 완전하고 간결하게 작성한다

테스트를 읽는 사람이 본문과 가까운 helper만 보고 준비 데이터, 실행 동작, 기대 결과를 이해할 수 있어야 한다. 과도한 stubbing, 멀리 떨어진 fixture, 불필요한 필드 나열은 줄인다. 하나의 테스트는 하나의 행동 또는 정책만 검증한다.

## 테스트 종류

### 도메인 정책 테스트

도메인 객체와 정책 클래스의 순수 비즈니스 규칙은 단위 테스트로 작성한다.

- Spring context를 띄우지 않는다.
- 실제 도메인 객체를 생성해서 검증한다.
- 경계값과 대표 실패 케이스를 포함한다.
- 예외는 메시지보다 `ErrorCode` 같은 안정적인 계약을 검증한다.

예: `AccountPolicyTest`, `PostPolicyTest`, `CommentPolicyTest`

### 애플리케이션 서비스 테스트

서비스의 분기, 권한, 협력자 호출 정책은 `@Tag("unit")`과 `MockitoExtension`을 사용한 단위 테스트로 작성한다.

- repository, port, 외부 collaborator는 mock으로 대체할 수 있다.
- 값 객체, 도메인 엔티티, 단순 정책 객체는 mock하지 않고 실제 객체를 사용한다.
- 결과값이나 상태 변화로 검증할 수 있으면 `verify`보다 assertion을 우선한다.
- 부수효과 발생 여부가 핵심 계약일 때만 `verify`, `never`를 사용한다.
- stubbing은 테스트에 필요한 값만 둔다. `lenient` stubbing은 사용하지 않는다.

예: `RegisterServiceTest`, `LoginServiceTest`, `PostCommandServiceTest`

### Web MVC 테스트

컨트롤러의 HTTP 계약은 `@WebMvcTest`, `MockMvc`, `@Tag("webmvc")`로 작성한다.

- 검증 범위는 status code, response body, validation error, security/error handler 연동이다.
- 비즈니스 분기는 application service 테스트 또는 integration 테스트에서 검증한다.
- service는 `@MockitoBean`으로 대체하고, controller가 의존하는 handler/config만 `@Import`한다.
- 요청/응답 DTO의 세부 필드 계약을 명확히 assertion 한다.

예: `LoginControllerTest`, `RegisterControllerTest`, `JwtControllerTest`

### 영속성 테스트

DB 제약, repository query, optimistic lock, JPA mapping은 `@DataJpaTest`, `@Tag("persistence")`로 작성한다.

- test profile과 H2를 사용한다.
- unique, not-null, length, foreign key, optimistic lock처럼 DB가 보장해야 하는 계약을 검증한다.
- auditing 등 JPA 설정이 필요하면 테스트 전용 `@TestConfiguration`으로 최소 구성만 import한다.
- DB 예외는 구현체 차이를 고려해 `DataIntegrityViolationException` 또는 `PersistenceException` 계열로 검증한다.

예: `AccountConstraintTest`, `AccountOptimisticLockTest`, `BoardConstraintTest`

### 통합 테스트

핵심 사용자 여정은 `@SpringBootTest`, `@ActiveProfiles("test")`, `@Tag("integration")`로 통합 테스트를 작성한다.

- 여러 service/repository가 함께 동작해야 의미가 있는 흐름만 통합 테스트로 올린다.
- 성공 흐름과 대표 실패 흐름을 적게, 그러나 끝까지 검증한다.
- write 후 read로 결과를 확인해 실제 저장/조회 경로가 연결되는지 본다.
- 테스트 간 데이터 격리를 위해 `@Transactional` 또는 명시적 cleanup을 사용한다.
- `@MockitoBean`은 외부 경계, 비결정적 collaborator, 테스트 데이터 확보가 어려운 collaborator에만 사용한다.
- `@MockitoBean`, `@Import`, profile/property 변경은 Spring test context cache를 깨뜨릴 수 있으므로 남발하지 않는다.

예: `PostIntegrationTest`, `CommentIntegrationTest`

### 설정/보안 회귀 테스트

보안 필터, CORS, 예외 응답, cookie/JWT 설정처럼 작은 변경이 런타임 장애로 이어질 수 있는 구성은 별도 회귀 테스트를 둔다.

- 설정 객체만 검증 가능한 경우에는 작은 단위 테스트로 작성한다.
- Spring 조립이 핵심이면 제한된 `@SpringBootTest` 또는 slice test를 사용한다.
- 성공 여부만 보지 말고 허용/차단 조건을 함께 검증한다.

예: `SecurityConfigRegressionTest`, `CorsConfigTest`

### 직렬화/호환성 테스트

JWT claim, cookie 속성, API 응답, 캐시 payload처럼 배포 중 구버전/신버전 호환성이 중요한 데이터 구조는 직렬화 테스트를 작성한다.

- 고정 입력을 직렬화한 결과가 기대 JSON 또는 필드 계약과 일치하는지 검증한다.
- snapshot/golden file을 도입할 경우 변경 diff를 리뷰에서 반드시 확인한다.
- 호환성 실패는 버저닝, migration, fallback 처리 중 하나로 해결하고 테스트 기대값만 무심코 갱신하지 않는다.

## 테스트 대역 사용 규칙

실제 객체를 기본값으로 둔다. mock은 테스트를 빠르게 만들지만 구현 세부사항과 강하게 결합시키므로 다음 경우에만 사용한다.

- 외부 시스템, 네트워크, 시간, 난수처럼 테스트를 비결정적으로 만드는 의존성
- 메일, 알림, 로그 전송처럼 비즈니스 외 부수효과를 만드는 의존성
- 복잡한 데이터 준비 비용이 테스트 가치보다 큰 collaborator
- 컨트롤러 slice 테스트에서 application service 경계를 고립해야 하는 경우

금지한다.

- 도메인 엔티티와 값 객체를 mock으로 만드는 것
- private 구현 순서나 내부 메서드 호출 횟수를 검증하는 것
- 검증하지 않는 stubbing을 대량으로 깔아두는 것
- 통합 테스트마다 다른 `@MockitoBean` 조합을 추가해 context cache를 계속 깨뜨리는 것

## 테스트 데이터 규칙

- 테스트 데이터는 테스트 클래스 안의 private factory method 또는 가까운 test support helper로 만든다.
- builder/helper 이름은 도메인 의미가 드러나야 한다. 예: `activeAccount()`, `savedPost()`
- 필수 필드만 명시하고, 검증과 무관한 값은 helper 기본값으로 숨긴다.
- 경계값은 숫자 의미가 드러나도록 상수나 display name으로 설명한다.
- 현재 시각이 필요한 코드는 가능한 `Clock` 또는 인자로 주입한다. `LocalDate.now()`와 `LocalDateTime.now()`를 직접 쓰는 테스트는 flake 원인이 될 수 있으므로 피한다.
- 외부 DB, 외부 API, 개발 서버에 의존하는 테스트는 CI 기본 테스트에 포함하지 않는다.

## 네이밍과 구조

- 테스트 클래스는 대상 클래스명 뒤에 `Test`를 붙인다.
- 테스트 package는 production package를 따른다.
- 테스트 메서드는 `method_condition_expectedResult` 형식을 기본으로 한다.
- `@DisplayName`은 한국어 문장으로 비즈니스 결과를 설명한다.
- 관련 시나리오는 `@Nested`로 묶고, 성공/실패/검증 오류처럼 읽는 순서가 자연스럽게 구성한다.
- parameterized test는 입력 조합이 동일한 정책을 검증할 때만 사용한다.

예시:

```java
@Test
@DisplayName("이미 존재하는 username이면 DUPLICATE_USERNAME 예외를 던진다")
void register_duplicateUsername_throwsDuplicateUsername() {
    // given
    // when
    // then
}
```

## Assertion 규칙

- Java 테스트 assertion은 AssertJ를 기본으로 사용한다.
- Web MVC 테스트는 `status`, `jsonPath`, header/cookie matcher로 HTTP 계약을 명확히 검증한다.
- 예외 검증은 타입과 안정적인 error code를 함께 확인한다.
- collection 검증은 size만 보지 말고 핵심 식별자나 필드 값을 함께 확인한다.
- 테스트가 통과하려면 반드시 기대 결과를 assertion 해야 한다. 단순히 예외가 없음을 확인하는 테스트는 `assertThatCode(...).doesNotThrowAnyException()`처럼 의도를 드러낸다.

## 태그와 실행

새 테스트에는 성격에 맞는 JUnit tag를 붙인다.

- `unit`: Spring context 없이 빠르게 도는 단위 테스트
- `webmvc`: controller slice와 HTTP 계약 테스트
- `persistence`: JPA/DB 제약 및 repository 테스트
- `integration`: Spring context 기반 사용자 여정 테스트

주요 명령:

```bash
./gradlew test
./gradlew check --continue
./gradlew test -PexcludeTags=integration
./gradlew :auth:test --tests '*RegisterServiceTest'
```

빠른 로컬 피드백이 필요하면 `integration`을 제외하고 먼저 돌린 뒤, PR 전에는 전체 `check`를 실행한다.

## 리뷰 체크리스트

- 이 테스트가 핵심 정책, API 계약, 데이터 제약, 사용자 여정 중 하나를 보호하는가?
- 구현 세부사항이 아니라 관찰 가능한 결과를 검증하는가?
- 테스트가 빠르고 독립적이며 반복 가능한가?
- mock이 필요한 이유가 명확한가?
- 테스트 데이터가 읽기 쉽고 과도하지 않은가?
- 실패했을 때 어떤 제품 동작이 깨졌는지 display name만 보고 알 수 있는가?
- 변경한 production code와 같은 PR에서 관련 테스트가 추가 또는 갱신되었는가?
