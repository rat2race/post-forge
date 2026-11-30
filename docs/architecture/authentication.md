# Authentication Architecture

이 문서는 인증/인가 흐름과 운영 경계를 설명한다. HTTP endpoint, request/response DTO, validation 상세는 [통합 API 명세의 Auth](../api/README.md#auth)를 canonical source로 둔다.

## Runtime Ownership

| 영역 | 소유 모듈 | 비고 |
| --- | --- | --- |
| 계정/권한 | `auth` | `accounts`, `account_roles` |
| JWT 발급/검증 | `auth` | access token은 stateless, refresh token은 Redis stateful |
| OAuth2 callback | `auth` + Spring Security | provider callback 이후 frontend에는 one-time exchange code만 전달 |
| route authorization | `app` | `PostForgeAuthorizationRules`에서 조립 |
| MVC 인증 예외 변환 | `auth` | `SecurityExceptionHandler`가 인증 예외를 `ErrorResponse`로 변환 |
| Security filter 오류 응답 | `auth` | `JwtAuthenticationEntryPoint` 401, `JwtAccessDeniedHandler` 403 |
| 공통 MVC 예외 변환 | `support` | `ExceptionResponseHandler`가 공통 예외와 최종 fallback 처리 |
| 공통 principal 계약 | `core` | `UserPrincipal` 기반 account id 사용 |
| Redis infrastructure | `support` | key ownership은 `auth`에 남김 |

## Core Rules

- 권한과 소유권 판단은 username이나 nickname이 아니라 `accountId`를 기준으로 한다.
- refresh token은 Redis에 저장하고 재발급 시 rotation한다.
- OAuth2 redirect URL에는 refresh token이나 access token을 노출하지 않는다.
- 로그인 실패, 이메일 인증, OAuth2 exchange code는 Redis guard/TTL state로 보호한다.
- 로그인 시도는 비밀번호를 대조하기 전에 센다([ADR-011](../decisions/adr-011-count-login-attempt-before-compare.md)). 아이디·IP 쌍마다 5분 안에 5번째 시도까지, 계정 전체로는 20번째 시도까지만 대조하고 그 뒤는 대조 없이 `429`로 5분 막는다. 성공하면 그 쌍의 수와 잠금을 지우고 계정 수에서 하나를 뺀다([ADR-019](../decisions/adr-019-login-lock-per-username-and-ip.md)).
- refresh token, 로그인 guard, 이메일 인증, OAuth2 exchange code의 Redis state 장애는 인증 안전성을 위해 fail-closed로 처리한다.
- Redis 명령은 2초, 연결은 1초 안에 끊는다(`spring.data.redis.timeout`·`connect-timeout`). 지정하지 않으면 Lettuce 기본 60초를 기다려 장애 중 로그인·메일 요청이 스레드를 붙잡는다. 끊기면 위 fail-closed 규칙대로 요청을 막는다. 로그인·인증 메일 발송은 가드가 `429 TOO_MANY_REQUESTS`로 막고, OAuth2 콜백은 frontend redirect 주소에 `?error=`를 붙여 리다이렉트한다. 토큰 재발급·OAuth2 교환·이메일 인증 확인·회원가입·로그아웃·비밀번호 변경은 Redis 예외를 따로 바꾸지 않아 `500 INTERNAL_SERVER_ERROR`가 된다. 막는 쪽을 고른 이유는 장애 중 무차별 대입·메일 폭주를 막는 것이 로그인 가용성보다 중요해서다.
- 인증 메일 발송이 실패하면(`MessagingException`·`MailException` 모두) `EMAIL_SEND_FAILED`로 응답하고, 요청 가드의 쿨다운은 이미 쓴 것으로 둔다. 메일 서버 장애는 대개 한동안 이어지므로 바로 다시 보내게 하면 실패만 쌓인다. 사용자는 쿨다운이 끝난 뒤 다시 요청한다.
- 계정 비활성 상태는 login, token reissue, OAuth2 exchange에서 거절한다.
- 존재하지 않는 username과 잘못된 password는 모두 `INVALID_CREDENTIALS`로 응답한다. 다만 비활성 계정은 비밀번호를 확인하기 전에 `403 ACCOUNT_NOT_ACTIVE`로 거절하므로, 비활성 계정이 있다는 사실은 드러난다.

## Error Handling Paths

인증 오류는 발생 위치에 따라 MVC Advice 또는 Security filter handler가 응답한다.

| 발생 위치/예외 | 처리 클래스 | 응답 |
| --- | --- | --- |
| MVC `BadCredentialsException` | `SecurityExceptionHandler` | `401 INVALID_CREDENTIALS` |
| MVC `UsernameNotFoundException` | `SecurityExceptionHandler` | `401 INVALID_CREDENTIALS` |
| MVC `DisabledException` | `SecurityExceptionHandler` | `403 ACCOUNT_NOT_ACTIVE` |
| MVC `AccessDeniedException` | `SecurityExceptionHandler` | `403 ACCESS_DENIED` |
| 보호 경로의 미인증 요청 | `JwtAuthenticationEntryPoint` | `401 UNAUTHORIZED` |
| 인증됐지만 권한이 부족한 요청 | `JwtAccessDeniedHandler` | `403 FORBIDDEN` |
| 그 밖의 MVC 예외 | `support.ExceptionResponseHandler` | 각 공통 오류 코드 또는 최종 `500 INTERNAL_SERVER_ERROR` |

`SecurityExceptionHandler`는 `HIGHEST_PRECEDENCE`, 공통 `ExceptionResponseHandler`는 `LOWEST_PRECEDENCE`다. 따라서 인증 예외는 auth 정책이 먼저 처리하고, 매핑되지 않은 MVC 예외만 공통 handler로 넘어간다.

`JwtAuthenticationFilter`는 유효하지 않거나 만료된 JWT를 발견하면 예외를 MVC로 전달하지 않고 `SecurityContext`를 비운 뒤 filter chain을 계속 진행한다. 보호 경로라면 이후 `JwtAuthenticationEntryPoint`가 401을 반환하고, 공개 경로라면 익명 요청으로 계속 처리한다.

## Token Boundary

- access token은 stateless이며 API 응답 후 `Authorization` header로 사용한다.
- 예외는 정지된 계정이다. 관리자가 계정을 정지하면 Redis에 표시(`account:blocked:{id}`)를 access token 수명만큼 두고, `JwtAuthenticationFilter`가 토큰을 읽을 때 이 표시가 있으면 `JwtAccessDeniedHandler`로 `403`을 응답한다. Redis가 응답하지 않으면 확인을 건너뛴다([ADR-015](../decisions/adr-015-suspend-account-blocks-issued-tokens.md)).
- refresh token은 Redis에 저장하는 stateful credential이며 재발급 때 rotation한다.
- OAuth2 handoff code는 짧은 TTL의 1회성 값이다.
- OAuth2 사용자 로드(`CustomOAuth2UserService.loadUser`)에는 트랜잭션을 걸지 않는다. 같은 사용자의 로그인 두 개가 동시에 가입하면 늦은 쪽 INSERT가 유니크 제약에 걸린다. 그 뒤 기존 계정 재조회는 새 트랜잭션에서 돌아야 한다. PostgreSQL은 실패한 트랜잭션의 다음 문장을 거절하고(25P02), Hibernate도 실패한 엔티티가 남은 세션을 flush하지 못한다. 외부 userinfo 호출 동안 DB 커넥션을 잡지 않는 효과도 있다. 역할은 조회 쿼리의 entity graph로 함께 읽어 트랜잭션 밖에서도 권한을 만든다.
- 소셜 로그인으로 새 계정을 만들 때 제공자가 이메일을 주지 않으면 `OAUTH_EMAIL_REQUIRED`, 그 이메일로 이미 다른 계정이 있으면 `OAUTH_EMAIL_ALREADY_REGISTERED`로 실패한다. 두 경우 모두 OAuth2 실패 handler가 frontend 콜백 주소에 `?error=`를 붙여 돌려보낸다. 같은 이메일의 계정을 자동으로 잇지 않는 이유는 [ADR-010](../decisions/adr-010-social-login-email-conflict.md)에 있다.

cookie 속성과 response header의 HTTP 계약은 [통합 API 명세의 Token/Cookie](../api/README.md#token--cookie)를 따른다.

## Browser Session Boundary

같은 출처의 화면(`/index.html`)은 refresh cookie(경로 `/api/auth`)와 localStorage(`pf.token`·`pf.name`·`pf.session`)를 쓰고, 열린 탭들은 [`static/auth.js`](../../app/src/main/resources/static/auth.js) 하나로 인증한다.

- 로그인·로그아웃·재발급은 같은 이름의 Web Lock(`pf-auth`)으로 탭 사이에서도 한 줄로 세운다. 응답의 `Set-Cookie`는 JS가 결과를 버려도 적용되므로, 이전 세션의 재발급 응답이 다른 계정의 로그인보다 늦게 오면 새 refresh cookie를 덮는다. 잠금은 앞 요청의 응답을 다 받은 뒤에 다음 요청을 보내게 해 이 순서를 막는다. Web Locks가 없는 비보안 출처에서는 탭 안의 순서만 지킨다.
- 로그인마다 새 세션 표식(`pf.session`)을 정하고 로그아웃 때 지운다. 요청을 보낼 때와 401을 받을 때 표식이 다르면 그 요청을 새 토큰으로 다시 보내지 않고, 늦게 온 재발급 토큰도 버린다.
- 다른 탭에서 세션 표식이 바뀌면(`storage` 이벤트) 이 탭도 새 계정 상태로 다시 그린다. 이전 계정의 화면에서 보낸 요청이 다른 계정의 토큰으로 나가지 않게 한다. 같은 세션의 토큰 재발급은 다시 그리지 않는다. 로그인은 토큰·이름을 먼저, 세션 표식을 마지막에 쓴다.
- 로그아웃은 서버의 refresh token도 지운다. access token이 만료됐으면 잠금 안에서 재발급받아 지운다.
- 서버는 검증과 교체를 한 번에 한다([ADR-002](../decisions/adr-002-refresh-token-rotation.md)). 같은 토큰으로 동시에 재발급하면 하나만 성공하고 나머지는 `401 INVALID_TOKEN`이다. 잠금은 같은 브라우저 안에서 그 `401`이 생기지 않게 한다.

