# Design

## Source of truth
- Status: Draft
- Last refreshed: 2026-05-16
- Primary product surfaces:
  - 게시글, 댓글/대댓글, 좋아요, 파일 업로드, 프로필, 인증을 제공하는 커뮤니티 API와 향후 Vercel/Vite 클라이언트.
  - AI 채팅, 문서 적재, AI 트렌드 분석 게시글을 다루는 AI/RAG 표면.
  - Swagger UI, 로컬 Test Console, Bruno/k6 스모크 산출물, collector/internal ingest 경로, 모니터링 문서를 사용하는 운영자/개발자 표면.
- Evidence reviewed:
  - `README.md`: 서비스 목적, 멀티 모듈 구조, 주요 기능, API 엔드포인트, OpenAPI 그룹, 테스트 자동화, 배포/모니터링.
  - `docs/prd/test-console-prd.md`: 로컬 Test Console의 사용자, 범위, 안전 경계, 조밀한 운영형 UI 방향.
  - `ops/src/main/resources/static/test-console/index.html`, `styles.css`, `app.js`: 현재 Test Console 레이아웃, 카드, 컨트롤, 실행 상태, 산출물 뷰어, 시각 토큰.
  - `ops/src/main/java/dev/iamrat/ops/testconsole/dto/TestConsoleDtos.java`: 콘솔의 action/result/artifact/coverage 모델.
  - `board/src/main/java/dev/iamrat/board/post/*`: 게시글 라우트와 title, summary, tags, category, author, timestamps, files, views, comments, likes, liked state 응답 필드.
  - `core/src/main/java/dev/iamrat/core/board/post/PostCategory.java`: `GENERAL`, `AI_ANALYSIS` 콘텐츠 카테고리.
  - `ai/src/main/resources/prompts/news-analysis-*.md`: 사실, 불확실성, 리스크, 출처 링크, 구조화된 마크다운을 요구하는 AI 분석 톤.
- Evidence gaps and assumptions:
  - 이 갱신 전 repo root에는 `DESIGN.md`가 없었다.
  - 이 repo 안에서는 프로덕션 공개 프론트엔드 소스가 확인되지 않았다. 아래 방향은 README의 Vercel/Vite 클라이언트 연동 언급이 외부 repo 또는 향후 작업이라는 가정 위에 작성한다.
  - 브랜드 자산, 로고, 공개 제품 스크린샷, Figma 자료는 확인되지 않았다.

## Brand
- Personality:
  - 신뢰감 있고 분석적이며 실용적인 커뮤니티 지식 도구.
  - AI 데모처럼 과장되기보다, 출처와 맥락을 차분히 보여주는 뉴스/이슈 해설 서비스에 가깝게 느껴져야 한다.
  - 운영자 도구는 조용하고 조밀하며 반복 작업에 강한 업무형 UI여야 한다.
- Trust signals:
  - 작성자/출처 메타데이터, 원문 링크, 작성/수정 시각, 카테고리, 태그, AI 생성 표시를 명확히 노출한다.
  - AI 트렌드 게시글은 사실과 해석, 확산 가능성, 불확실성, 리스크를 분리해 보여준다.
  - Test Console과 모니터링 인접 화면은 상태, 타임스탬프, BASE_URL, 산출물 경로, 실행 결과를 검증 가능하게 표시한다.
- Avoid:
  - 선정적인 뉴스 톤, 어두운 crypto/AI 과시형 스타일, 출처 없는 "마법 같은 AI" 표현.
  - 콘텐츠와 상태 확인이 먼저 필요한 화면에서 마케팅 랜딩 페이지처럼 시작하는 구성.
  - 로컬 도구에서 임의 shell 실행이나 프로덕션 부하 제어가 가능한 것처럼 보이는 UI.

## Product goals
- Goals:
  - 독자와 회원이 커뮤니티 게시글과 AI 트렌드 분석을 빠르게 발견하고 토론하게 한다.
  - 회원가입/로그인, 글쓰기, 수정, 첨부파일, 댓글, 대댓글, 좋아요 흐름을 예측 가능하게 만든다.
  - AI 분석 글은 요약, 핵심 사실, 해석, 불확실성, 리스크, 출처 링크를 전면에 두어 읽을 가치와 신뢰도를 판단하게 한다.
  - 개발자/운영자가 Swagger, Test Console, Bruno/k6 산출물, collector/ingest 상태로 API 건강도를 빠르게 확인하게 한다.
- Non-goals:
  - Bruno, k6, Grafana, Swagger를 자체 대시보드로 대체하지 않는다.
  - Test Console을 범용 터미널, 호스팅 QA 플랫폼, 프로덕션 부하 콘솔, 다중 사용자 관리자 제품으로 확장하지 않는다.
  - AI 출력을 검증된 사실처럼 포장하거나 출처를 숨기지 않는다.
- Success signals:
  - 사용자가 목록에서 `GENERAL`과 `AI_ANALYSIS`를 열람 전에 구분할 수 있다.
  - 인증 사용자가 작성/댓글/좋아요/업로드를 완료하면서 권한과 소유자 상태를 이해할 수 있다.
  - AI 트렌드 글은 요약, 근거, 불확실성, 태그, 출처가 보여 신뢰 여부를 빠르게 판단할 수 있다.
  - 운영자는 한 화면에서 허용된 로컬 테스트 액션, pass/fail, latency, findings, improvements, raw artifacts를 이해할 수 있다.

## Personas and jobs
- Primary personas:
  - Guest reader: 로그인 전 게시글과 댓글을 탐색하고 검색하는 방문자.
  - Community account holder: 글을 쓰고, 파일을 첨부하고, 댓글/대댓글과 좋아요로 참여하며 프로필을 관리하는 회원.
  - AI trend reader: 사실, 리스크, 불확실성, 출처가 정리된 짧은 트렌드 해설을 원하는 독자.
  - Developer/operator: Swagger, Test Console, 스모크 리포트, collector/ingest 상태, 모니터링 문서로 API를 검증하는 사용자.
  - Admin/manager: 작성자 권한을 넘어선 수정/삭제, internal ingest, 보호된 운영 경로에 접근할 수 있는 역할.
- User jobs:
  - 키워드, 카테고리, 요약, 태그, 작성자, 최신순 기준으로 관련 게시글을 빠르게 찾는다.
  - AI 분석이 읽고 토론할 만큼 신뢰할 수 있는지 판단한다.
  - 인증/권한/검증 조건을 이해하며 낮은 마찰로 참여한다.
  - Presigned URL 흐름으로 첨부파일을 안전하게 업로드/다운로드한다.
  - CLI 명령을 외우지 않고도 로컬 스모크 테스트를 실행하고 Bruno/k6 결과를 해석한다.
- Key contexts of use:
  - 모바일/데스크톱에서 읽기와 가벼운 커뮤니티 참여.
  - 데스크톱 중심의 글쓰기, 파일 관리, 프로필 관리, 운영/테스트 작업.
  - BASE_URL, generated tests, raw artifacts가 중요한 로컬 개발 또는 staging-like 검증.

## Information architecture
- Primary navigation:
  - Public client: Posts, AI Analysis, Search, Write, Chat, Profile, Sign in/up.
  - Operator/dev client: Test Console, Swagger/OpenAPI, Reports/Artifacts, Setup, Monitoring docs.
  - API docs: `auth`, `board`, `ai`, `ingest`, `internal`, `all` 그룹과 app에 조립된 collector 경로.
- Core routes/screens:
  - Public/guest: 게시글 목록/검색, 게시글 상세, 댓글 스레드, 인증 진입, 이메일 인증 결과.
  - Account: 게시글 에디터, 파일 업로드 상태, 댓글/대댓글 작성, 좋아요 상태, 프로필/닉네임/비밀번호 변경.
  - AI: AI 분석 피드/필터, AI 게시글 상세, 채팅 패널, 인증 사용자에게 노출되는 경우 문서 적재 상태.
  - Ops/dev: `/test-console/`, `/swagger-ui.html`, 그룹별 OpenAPI, setup/test report artifacts, 권한 있는 collector trigger/status.
- Content hierarchy:
  - 게시글 목록 카드/행: 카테고리, 제목, 요약, 태그, 작성자/닉네임, 작성/수정 시각, 댓글/좋아요/조회수.
  - 게시글 상세: 제목, 카테고리, 요약, 본문, 첨부파일, AI/출처 표시, 참여 액션, 댓글.
  - AI 분석 본문: 제목, 1-2줄 요약, 핵심 사실, 해석, 확산 신호, 리스크/불확실성, 출처 링크, 태그.
  - Test Console: 환경 컨트롤과 실행 액션을 먼저 두고, setup status, latest result, findings/improvements, coverage, raw artifacts, command output 순서로 배치한다.

## Design principles
- Principle 1:
  - 출처와 provenance를 숨기지 않는다. AI 분석, 원문 링크, 작성자, 시각, generated artifacts, 실행 명령은 검증 가능해야 한다.
- Principle 2:
  - 읽기 전에 스캔 가능해야 한다. 요약, 태그, 상태 칩, 구조화된 섹션으로 사용자의 주의 비용을 낮춘다.
- Principle 3:
  - 커뮤니티 경험과 운영자 제어면을 분리한다. 커뮤니티 UI는 접근 가능하고, Test Console/Swagger 인접 화면은 조밀하고 업무형이어야 한다.
- Principle 4:
  - 안전 경계를 UI에 반영한다. 인증 필요, 작성자/관리자 권한, internal API key, 허용된 test action은 명확히 제한되어야 한다.
- Tradeoffs:
  - 운영자 표면은 장식보다 실용적 밀도를 우선한다.
  - AI 게시글은 짧은 자극적 제목보다 출처 기반 설명력을 우선한다.
  - 별도 디자인 시스템을 서둘러 만들기보다 Spring/OpenAPI/Test Console의 기존 계약과 용어를 먼저 재사용한다.

## Visual language
- Color:
  - 기본은 밝은 neutral 배경, 흰 panel, 어두운 본문, muted gray 보조 텍스트, 얇은 border.
  - primary/positive accent는 기존 Test Console의 `--accent: #0f766e` 계열 teal/green을 기준으로 한다.
  - semantic color는 passed/ok=green, running/warning/skipped=amber, failed/error/timeout=red로 유지한다.
  - AI 분석은 neon/gradient 팔레트 대신 카테고리 배지, 출처, 상태 표시로 구분한다.
- Typography:
  - Test Console이 사용하는 Inter/system sans-serif를 기준으로 한다.
  - 게시글 목록/상세는 읽기 편한 크기와 줄간격을 우선하고, 큰 타입은 제목과 페이지 헤더에만 제한한다.
  - raw artifact, command output, endpoint, token, code-like content에만 monospace를 사용한다.
- Spacing/layout rhythm:
  - 운영 화면은 8-16px의 compact rhythm을 유지하고, 공개 읽기/상세 화면은 조금 더 여백을 둔다.
  - 주요 page section은 full-width band 또는 constrained unframed layout을 우선하고, cards는 반복 게시글, 상태 요약, artifact, modal에만 사용한다.
- Shape/radius/elevation:
  - radius는 기존 panel/card 스타일처럼 8px 이하를 유지한다.
  - subtle border와 낮은 shadow만 사용한다. elevation은 장식이 아니라 그룹 구분에만 쓴다.
- Motion:
  - hover, loading, run timer, optimistic feedback에 짧은 전환만 사용한다.
  - 큰 장식 motion은 피하고 reduced motion을 존중한다.
- Imagery/iconography:
  - source favicon/logo, file icon, category/status icon, 명확한 action icon처럼 실제 의미가 있는 이미지를 우선한다.
  - 아키텍처/ERD 이미지는 문서나 개발자 표면에 두고, 제품 hero 장식으로 쓰지 않는다.

## Components
- Existing components to reuse:
  - Test Console의 shell/topbar, environment form, action buttons, setup/status cards, latest-result cards, findings/improvements lists, coverage areas, artifact select, raw output blocks, command stdout/stderr panels.
  - OpenAPI 그룹 문서와 DTO 필드를 labels/states의 source of truth로 사용한다.
  - Post DTO 구조: title, summary, tags, category, nickname, timestamps, files, views, comment count, like count, liked state.
- New/changed components:
  - 카테고리 배지, 요약, 태그, engagement metrics를 갖춘 게시글 목록 아이템.
  - 핵심 사실, 해석, 불확실성/리스크, 출처 링크를 구분하는 AI analysis card/detail.
  - 제목/본문 길이와 HTML tag 제한을 보여주는 게시글 editor.
  - 1-depth reply, ownership action, liked state, deleted/error state를 갖춘 댓글 thread.
  - presigned upload/download 상태를 다루는 파일 attachment manager.
  - 이메일 인증, OAuth exchange, token expiry/reissue, 닉네임/비밀번호 변경을 다루는 auth/profile forms.
  - message composer, context disclosure, loading/error state, safe markdown rendering을 갖춘 chat panel.
- Variants and states:
  - Auth state: guest, authenticated user, owner, admin/manager, expired token, email unverified, OAuth error.
  - Content state: empty feed/search, loading feed, filtered result, AI-generated label, stale/modified post, deleted/permission denied.
  - Test state: idle, running with elapsed time, passed, failed, timeout, missing tool, unreadable artifact, no result.
- Token/component ownership:
  - 별도 frontend repo가 token을 정의하기 전까지, 이 repo의 구체적 UI token 근거는 `ops/src/main/resources/static/test-console/styles.css`다.
  - 공유 labels/states는 숨은 프론트 전용 용어보다 API DTO/OpenAPI와 맞춘다.

## Accessibility
- Target standard:
  - 공개 웹과 운영자 웹 표면 모두 WCAG 2.2 AA를 목표로 한다.
- Keyboard/focus behavior:
  - action, filter, artifact selector, editor, dialog, like/comment control은 모두 keyboard로 접근 가능해야 한다.
  - 실행 액션과 위험 액션은 visible focus, disabled state, 필요한 경우에만 confirmation을 제공한다.
- Contrast/readability:
  - 밝은 배경에서 본문과 semantic status color의 contrast를 유지한다.
  - 카테고리/상태를 색상만으로 전달하지 않고 텍스트 또는 아이콘 라벨을 함께 둔다.
- Screen-reader semantics:
  - feed/detail/test section은 semantic heading을 사용한다.
  - run state, loading, success/failure, validation error, result summary 갱신은 필요한 경우 live region으로 알린다.
  - AI-generated content와 source list를 명확히 표시한다.
- Reduced motion and sensory considerations:
  - timer와 loading indicator는 방해되지 않아야 한다.
  - `prefers-reduced-motion`에서는 motion을 줄이거나 끈다.

## Responsive behavior
- Supported breakpoints/devices:
  - 공개 browsing/reading은 mobile, tablet, desktop을 지원한다.
  - writing, file management, Swagger, Test Console은 desktop-first지만 좁은 화면에서도 기본 작업은 가능해야 한다.
- Layout adaptations:
  - public feed는 mobile에서 single column, desktop에서 content density가 필요할 때 list+filter 또는 two-column을 사용한다.
  - post detail은 content를 먼저 두고 metadata/actions는 title 주변에 배치하며, mobile에서는 title 아래로 내린다.
  - Test Console은 현재 구현처럼 two-column grid에서 one-column layout으로 collapse한다.
- Touch/hover differences:
  - 필수 action을 hover-only로 숨기지 않는다.
  - mobile public flow의 touch target은 최소 44px를 목표로 하고, desktop-only 운영 table은 조밀도를 허용한다.

## Interaction states
- Loading:
  - feed, detail, comments, chat, artifact read, test run에는 skeleton 또는 compact progress indicator를 둔다.
  - Test Console은 실행 중 elapsed time을 보여주고 충돌 가능한 action을 disabled 처리한다.
- Empty:
  - empty feed/search는 filter/search 맥락과 reset 또는 write action을 제공한다.
  - empty comments는 인증 사용자에게 첫 댓글 작성을 유도하고 guest에게는 sign-in 안내를 보여준다.
  - empty artifacts/coverage는 "아직 생성되지 않음"과 "setup 오류로 missing"을 구분한다.
- Error:
  - API validation error는 원인이 된 field/action 옆에 연결한다.
  - auth/permission error는 sign-in, ownership, admin role, internal key 중 무엇이 필요한지 알려준다.
  - AI/chat failure는 입력을 잃어버린 것처럼 보이지 않게 draft/message를 보존한다.
- Success:
  - create/update/delete/like/upload 성공은 inline state 변화와 짧은 toast/status로 확인시킨다.
  - test success는 pass status, timestamp, BASE_URL, Bruno/k6 status, raw artifacts를 함께 보여준다.
- Disabled:
  - disabled action은 missing auth, running command, missing tool, unsupported production load, invalid form처럼 이유를 알 수 있어야 한다.
- Offline/slow network, if applicable:
  - 가능한 곳에서는 draft를 보존하고 client connectivity 문제와 server/API failure를 구분한다.
  - 운영자 도구는 timeout과 failed command를 별도 상태로 보여준다.

## Content voice
- Tone:
  - 한국어 우선, 간결하고 사실적이며 차분한 톤.
  - 커뮤니티 copy는 접근 가능하게, 운영자 copy는 명시적이고 실용적으로 쓴다.
- Terminology:
  - 게시글, 댓글, 대댓글, 좋아요, 첨부파일, AI 분석, 출처, 위험/불확실성, 테스트 실행, 산출물, 스모크 테스트를 일관되게 사용한다.
  - endpoint name, artifact id, runner action, status value는 docs나 운영 UI에서 monospace로 표시한다.
- Microcopy rules:
  - AI 확신을 과장하지 않는다. "정답", "확정"보다 "분석", "가능성", "불확실성", "출처"를 우선한다.
  - validation message는 무엇을 어떻게 고쳐야 하는지와 알려진 제약을 함께 말한다.
  - 운영자 error message는 secret 노출 위험이 없을 때만 safe stdout/stderr tail 또는 artifact path를 보여준다.

## Implementation constraints
- Framework/styling system:
  - Backend/API: Java 21, Spring Boot 3.5.x, Spring Security, Spring Data JPA, SpringDoc OpenAPI.
  - 현재 in-repo UI: Spring Boot가 `/test-console/`에서 서빙하는 static HTML/CSS/JS.
  - README는 Vercel/Vite client 연동을 언급하지만, 이 repo에서 공개 Vite frontend source는 확인되지 않았다.
- Design-token constraints:
  - 확인된 concrete token은 `ops/src/main/resources/static/test-console/styles.css`의 CSS variables다.
  - 더 넓은 frontend ownership 결정 없이 새 token package나 dependency를 도입하지 않는다.
- Performance constraints:
  - feed/detail API는 summary, pagination, stable metadata를 사용해 scan speed를 보존해야 한다.
  - Test Console은 기존 runner artifact 위의 얇은 orchestration UI로 남아야 하며 무거운 dashboard가 되어서는 안 된다.
- Compatibility constraints:
  - Public client는 JWT, refresh rotation, OAuth exchange, email verification, role/ownership permission, internal API boundary를 지켜야 한다.
  - Collector trigger는 관리자용 운영 action이며 일반 공개 커뮤니티 action처럼 보이면 안 된다.
  - S3 흐름은 presigned URL을 사용하므로 direct upload/download URL expiry와 retry state를 다뤄야 한다.
- Test/screenshot expectations:
  - 이 repo의 UI 작업은 static Test Console 렌더링과 API-driven state를 검증한다.
  - 향후 public frontend 작업은 feed/detail/auth/editor/comment/upload/chat 핵심 흐름 테스트와 mobile/desktop responsive screenshot을 포함한다.
  - 운영자 action은 allowed action id, blocked unknown action, loading/disabled state, command result rendering, malformed/missing artifact handling을 테스트한다.

## Open questions
- [ ] 공개 Vercel/Vite 클라이언트가 다른 repo에서 관리되는가, 그리고 이 `DESIGN.md`를 cross-repo source of truth로 삼을 것인가?
- [ ] 현재 neutral/teal 운영형 팔레트를 넘어서는 PostForge 고유 visual identity가 필요한가?
- [ ] 첫 출시 우선순위는 일반 커뮤니티 독자, AI 트렌드 독자, backend/API 평가자, internal operator 중 누구인가?
- [ ] AI chat은 공개 회원 기능, 개발/demo 기능, admin/operator 기능 중 어디에 속해야 하는가?
- [ ] 커뮤니티 참여를 키우기 전에 moderation/reporting flow가 필요한가?
- [ ] AI-generated posts에 model/version, generation timestamp, collector source, related-news history를 공개 UI에 표시해야 하는가?
