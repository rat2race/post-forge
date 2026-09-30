# 뉴스 MVP 검증 — 2026-09-29

## 발견 및 수정

자동 수집은 `NEWS`로 게시하지만 정적 홈페이지의 기본 요청은 `PRODUCT_LAUNCH_NEWS`였다.
브라우저에서 실제 첫 목록 요청을 검사해 문제를 재현했다.

- 기본 뉴스 탭을 `NEWS`로 변경하고 기존 출시뉴스 탭을 따로 유지했다.
- 일반 뉴스 상세 배지와 작은 화면에서 탭 줄바꿈을 적용했다.
- 로컬 데모 시드에 `NEWS` 가상 기사 1건을 추가했다.
- README의 중단 작업 재시도 설명과 HTTP 스모크의 자동 뉴스 조회 예제를 수정했다.

## 검증 결과

| 검증 | 결과 |
| --- | --- |
| `./gradlew check :app:bootJar` | 601개 중 600개 통과, 실 API 전용 1개 기본 생략; 빌드 성공 |
| `CollectedNewsFlowTest` | 실제 H2 DB에서 수집·게시 → 공개 목록 API → 다음 날 분야별 데일리 → 관리자 작업 상태 조회 → 재실행 중복 방지 통과 |
| 브라우저 | API 응답 대역을 사용해 기본 NEWS 목록·분야 필터·상세 배지·기존 출시뉴스 탭·375px 화면 확인, JS 오류 없음 |
| PostgreSQL | 별도 임시 DB에서 V0000~V0006 적용 및 데모 시드 2회 실행, 중복 없이 NEWS 1/출시뉴스 6/데일리 1/일반글 1건 확인 후 임시 DB 삭제 |
| 실제 Naver | `./gradlew :source:test -PnaverSmoke=true --tests '*NaverNewsSmokeTest'` — 검색 1회, 최대 3건, 생략 없이 1개 통과 |
| 로컬 Ollama 임베딩 | `/v1/embeddings`, `bge-m3`: 1024차원, 약 2.53초 |
| 로컬 Ollama 뉴스 작성 | `/v1/chat/completions`, `qwen3:8b`: 현재 뉴스 프롬프트와 가상 기사 입력, 약 62.68초, 유효한 JSON·필수 필드·LIVING 분류 확인 |
| 정적 확인 | `git diff --check` 통과 |

## 검증 범위

외부 모델과 Naver 검사는 각 연동을 분리해 호출했다. 생성 결과를 실제 앱 DB나 공개 게시판에 저장하지 않았다.
운영 LLM Gateway·Cloudflare를 경유한 전체 배포 경로 및 장시간 연속 스케줄 실행은 이번 검증에 포함하지 않았다.
기존 앱 DB에는 시드나 마이그레이션을 적용하지 않았다.
