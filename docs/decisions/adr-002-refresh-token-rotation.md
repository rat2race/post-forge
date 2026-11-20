# ADR-002 Refresh Token Rotation

## 배경

PostForge는 access token을 stateless JWT로 처리한다.
하지만 access token만으로는 로그아웃, 장기 세션 유지, 탈취 refresh token 무효화 같은 상태성 요구를 다루기 어렵다.

## 결정

refresh token은 계정별 Redis key `refresh_token:{accountId}`에 저장하고, 재발급 때마다 새 refresh token으로 rotation한다.

## 영향

- 로그아웃과 비밀번호 변경은 Redis refresh token 삭제로 다음 재발급을 차단할 수 있다.
- 탈취된 refresh token은 rotation 이후 Redis 저장값과 불일치하므로 재사용이 막힌다.
- 이미 발급된 access token은 stateless라 만료 전까지 유효하다. 즉시 폐기가 필요하면 access token blacklist, token version, logout-after timestamp 같은 추가 상태가 필요하다.
- 검증과 교체는 Redis Lua 스크립트 하나로 한다(2026-11-20). 같은 refresh token으로 동시에 재발급이 들어오면 하나만 성공하고 나머지는 `401 INVALID_TOKEN`이다.

## 원자적 교체 (2026-11-20)

처음에는 검증(GET)과 저장(SET)이 따로였다. 그 사이에 들어온 요청은 모두 검증을 통과했다.

- 2026-11-18 실험: 같은 refresh token으로 20건을 동시에 재발급하면 12건이 `200`, 8건이 `401`이었다.
- 같은 실험에서 로그아웃과 재발급을 동시에 보내면 10번 모두 로그아웃 뒤에도 세션이 살아 있었다. 재발급의 저장이 로그아웃의 삭제 뒤에 실행된 경우다.

지금은 "저장된 값이 요청의 토큰과 같으면 새 토큰으로 바꾼다"를 스크립트 하나로 실행한다. 진 요청은 `401 INVALID_TOKEN`이다. 로그아웃이 먼저 지웠으면 재발급은 비교에서 실패하고, 재발급이 먼저면 로그아웃이 새 토큰을 지운다.

직전 토큰을 몇 초 동안 허용하는 유예 창은 두지 않았다. 탈취된 토큰도 그 시간만큼 통하고, 프론트가 재발급을 탭 사이 Web Lock으로 하나씩 보내므로 같은 브라우저에서는 경합이 생기지 않는다.

- 같은 계정을 여러 기기에서 쓰면 한 기기의 재발급이 다른 기기의 refresh token을 무효로 만든다. 계정당 refresh token이 하나이기 때문이고, 이 결정 전에도 같았다.
- 클라이언트는 `401 INVALID_TOKEN`을 받으면 다시 로그인해야 한다.

## 관련 문서

- [Authentication Architecture](../architecture/authentication.md)
