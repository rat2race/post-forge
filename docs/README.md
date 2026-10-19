# PostForge 문서 안내

PostForge는 CRUD 게시판이다. 가장 단순한 구조로 구현하고 부하 테스트로 찾은 병목만 고친다([ADR-009](./decisions/adr-009-single-module-board.md)).

| 위치 | 정본 책임 |
| --- | --- |
| [`api/`](./api/README.md) | endpoint, 요청·응답, HTTP status, 인증 조건 |
| [`decisions/`](./decisions/) | 선택 이유, 대안, 트레이드오프. 대체된 결정은 당시 기록으로 남긴다 |
| [`performance/`](./performance/README.md) | 측정 방법과 실행 기록 |
| [`troubleshooting/`](./troubleshooting/) | 실제로 겪은 문제의 기록(당시 코드 기준) |
| [`superpowers/`](./superpowers/) | 설계 문서와 구현 계획 |
| `app/src/main/resources/db/migration/V1__init.sql` | 스키마 |

## 작성 원칙

- 코드·설정·endpoint와 어긋난 설명을 발견하면 정본부터 고친다.
- 측정 문서는 환경, 실행 명령, commit, 원본 위치를 적는다.
- 지난 기록(ADR, troubleshooting, performance/runs)은 당시 사실을 보존하고 현재 동작처럼 쓰지 않는다.
- 내부 IP, credential, token, 운영 사용자 데이터는 문서에 남기지 않는다.
