# Git 컨벤션

## 브랜치

- `master`: 기본 브랜치. 직접 push하지 않고 PR로만 병합한다.
- `release/postforge-*`: 버전별 작업 브랜치. 작은 변경은 여기에 바로 커밋한다.
- 따로 검토할 변경은 release 브랜치에서 분기하고 병합 후 삭제한다.

```
<type>/<짧은-설명>
```

예: `feature/m0-hardening`, `fix/doc-code-alignment`

`release/postforge-skill`에 push하면 CI가 테스트 뒤 `postforge-skill` 이미지를 Docker Hub에 올린다. `docs/**`와 `README.md`만 바꾼 push는 CI가 돌지 않는다.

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
- 병합 전 CI(APP-CI) 테스트가 통과해야 한다.
- Squash하지 않고 merge commit으로 병합한다.
