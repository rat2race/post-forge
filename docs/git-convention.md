# Git 컨벤션

## 브랜치

- `master`: 기본 브랜치. 직접 push하지 않고 PR로만 병합한다.
- `release/postforge-skill`: 게시판 통합 브랜치. 직접 push하지 않고 PR로만 병합한다.
- 그 밖의 `release/postforge-*`: 버전별 작업 브랜치. 작은 변경은 여기에 바로 커밋한다.
- 작업 브랜치는 PR을 보낼 release 브랜치에서 분기하고 병합 후 삭제한다. 이름의 `<type>`은 `feature`이거나 아래 커밋 type이다.

```
<type>/<짧은-설명>
```

예: `feature/m0-hardening`, `fix/doc-code-alignment`, `ci/claude-review`

PR이 `release/postforge-skill`에 병합되면 CI가 테스트를 다시 돌린 뒤 `postforge-skill` 이미지를 Docker Hub에 올린다. `docs/**`와 `README.md`만 바꾼 병합에서는 CI가 돌지 않아 이미지도 만들지 않는다.

## 커밋 메시지

```
<type>(<scope>): <요약>

- <변경점>
- <변경점>
```

예:

```
refactor(app): 모듈이 쓰는 빈을 각 모듈로 옮김

- PasswordEncoder·AuthenticationManager 빈을 auth의 AuthenticationConfig로 옮김
- app의 SecurityConfig에는 필터 체인 조립만 남김
```

| type | 용도 |
|---|---|
| `feat` | 새 기능 |
| `fix` | 버그 수정 |
| `refactor` | 동작 변화 없는 코드 개선 |
| `test` | 테스트 추가·수정 |
| `docs` | 문서 |
| `build` | 빌드, 이미지, 의존성 |
| `ci` | CI 워크플로 |
| `chore` | 그 밖의 설정·정리 |

- scope는 모듈 이름(`core`, `support`, `app`, `auth`, `board`)이다. 여러 모듈이면 쉼표로 잇고(`auth,board`), 레포 전체에 걸치면 뺀다(`docs: ...`).
- 요약은 한국어로, 마침표 없이 짧게 쓴다. 이유를 요약에 몰아 쓰지 않는다.
- 본문은 빈 줄 뒤 `- ` 목록으로, 한 줄에 변경점 하나를 적는다.
- 커밋 하나에는 한 가지 변경만 담는다.
- `Co-Authored-By` 같은 트레일러는 넣지 않는다.

## Pull Request

- 제목은 커밋과 같은 `<type>(<scope>): <요약>` 형식이다.
- 본문에는 무엇을 왜 바꿨는지와 확인한 방법을 적는다.
- 게시판 작업의 PR 대상은 `release/postforge-skill`이다. 기본 브랜치가 `master`라 PR을 열 때 직접 고른다(`gh pr create --base release/postforge-skill`).
- 병합 전 CI(APP-CI) 테스트가 통과해야 한다. 문서만 바꾼 PR에서도 돈다.
- PR을 열거나 커밋을 더하면 Claude가 리뷰해 인라인 코멘트와 요약 코멘트를 남긴다. draft, fork, Dependabot PR은 리뷰하지 않는다. 지적은 고치거나 반영하지 않는 이유를 답한 뒤 병합한다.
- PR의 코드 줄 코멘트나 리뷰 본문에 `@claude`를 쓰면 Claude가 답한다. 답만 하고 커밋은 하지 않는다. 대화 탭의 일반 코멘트는 `claude-mention.yml`이 기본 브랜치에도 있어야 동작한다.
- Squash하지 않고 merge commit으로 병합한다.
