# 학습 플랫폼 단순 흐름 5단계: 가입 화면·메일 인증 화면·신고 연락처 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 누구나 화면에서 가입할 수 있게 한다(A안). 인증 메일의 링크가 열 화면을 만든다. 신고 연락처를 공지한다.

**Architecture:**
- 백엔드 API는 이미 있다: `POST /api/auth/email/send`, `GET /api/auth/email/verify`, `POST /api/auth/register`.
- 지금 인증 메일 링크(`app.email.verification-base-url`)는 없는 프런트 경로 `/email/verify`를 가리킨다. 이것을 정적 화면 `verify-email.html`로 바꾼다.
- `index.html`에 가입 창을 더한다.
- 서버 배포(운영 설정, DB 분리, 이미지)는 사용자가 한다. 이 계획은 그에 필요한 레포 안 변경과 문서만 다룬다.

**Tech Stack:** Spring Boot 3.5.14(Spring Security 정적 경로 규칙), 정적 HTML/JS, Mailpit(로컬 메일 확인)

**Spec:** `docs/superpowers/specs/2026-10-19-study-simple-flow-design.md`

**선행:** 1~4단계 계획이 끝나 있어야 한다.

## Global Constraints

- 작업 브랜치는 `release/postforge-study`다. push하지 않는다.
- 커밋 메시지 형식:
  - 첫 줄은 한국어로 `type(scope): 요약`이다.
  - 빈 줄 하나를 두고 `- ` 목록을 쓴다. 한 줄에 변경점 하나다.
  - `Co-Authored-By` 줄은 넣지 않는다.
- 동작을 바꾸면 그 동작을 설명하는 문서를 같은 커밋에서 고친다.
- 운영 설정(docker-compose.prod.yml, application-prod.yml, .env)은 레포 밖이다. 이 계획에서 만들거나 고치지 않는다. 필요한 값은 README에 적기만 한다.
- 소셜 로그인 화면은 만들지 않는다(spec 범위 밖).
- 신고 연락처는 사용자가 정한 값만 쓴다. 정하지 않았으면 커밋하지 않는다.

## File Structure

- 만듦: `app/src/main/resources/static/verify-email.html`
- 고침:
  - `app/src/main/resources/application.yml`(인증 링크 경로)
  - `app/src/main/resources/static/index.html`(가입 창, 신고 연락처)
  - `app/src/main/java/dev/iamrat/app/config/security/PostForgeAuthorizationRules.java`
  - `app/src/test/java/dev/iamrat/app/config/security/SecurityConfigRegressionTest.java`
- 문서: `README.md`, `docs/api/README.md`, `docs/policy.md`

---

### Task 13: 가입 창, 메일 인증 화면, 신고 연락처

**Interfaces:**
- Consumes:
  - `POST /api/auth/email/send {email}` → 204
  - `GET /api/auth/email/verify?token=` → 200 `{message, email}`
  - `POST /api/auth/register {username, password, email, nickname}` → 201
  - `auth.js`의 `post`, `login`
- Produces: 공개 정적 경로 `/verify-email.html`

- [ ] **Step 1: 인증 화면이 로그인 없이 열리는지 보는 테스트를 쓴다**

`app/src/test/java/dev/iamrat/app/config/security/SecurityConfigRegressionTest.java`의 `studyPage_isPublic` 아래에 넣는다.

```java
    @Test
    @DisplayName("이메일 인증 화면은 로그인 전에도 열린다")
    void verifyEmailPage_isPublic() throws Exception {
        mockMvc.perform(get("/verify-email.html"))
            .andExpect(status().isOk());
    }
```

Run: `./gradlew :app:test --tests dev.iamrat.app.config.security.SecurityConfigRegressionTest`
Expected: FAIL. 파일이 없고 경로도 공개 목록에 없다. 응답은 401이나 404다.

- [ ] **Step 2: 인증 화면을 만들고 공개 경로에 넣는다**

`app/src/main/resources/static/verify-email.html`:

```html
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>PostForge 이메일 인증</title>
<style>
:root{--ground:#f3f6f6;--surface:#ffffff;--ink:#10201f;--ink-2:#46585a;--rule:#d6dedf;--accent:#0d5c63;--accent-ink:#ffffff;
  --sans:'IBM Plex Sans KR',-apple-system,'Apple SD Gothic Neo',system-ui,sans-serif}
@media (prefers-color-scheme: dark){:root{--ground:#0d1415;--surface:#131c1d;--ink:#e5eded;--ink-2:#a1b3b3;--rule:#253334;--accent:#52b5bc;--accent-ink:#0d1415}}
*{box-sizing:border-box}
body{margin:0;background:var(--ground);color:var(--ink);font-family:var(--sans);font-size:15.5px;line-height:1.65}
main{max-width:30rem;margin:3rem auto;padding:1.4rem 1.5rem;background:var(--surface);border:1px solid var(--rule)}
h1{font-size:1.2rem;margin:0 0 .6rem}
p{color:var(--ink-2)}
a.btn{display:inline-block;background:var(--accent);color:var(--accent-ink);padding:.4rem .9rem;border-radius:3px;text-decoration:none;font-size:.88rem}
</style>
</head>
<body>
<main>
  <h1>이메일 인증</h1>
  <p id="msg">확인하는 중이에요…</p>
  <a class="btn" href="/#/">학습 화면으로</a>
</main>
<script>
'use strict';
// 인증 메일의 링크가 여는 화면. 링크의 일회용 토큰을 서버에 넘기고 결과만 보여 준다.
(async () => {
  const msg = document.getElementById('msg');
  const verificationToken = new URLSearchParams(location.search).get('token');
  if (!verificationToken) { msg.textContent = '인증 링크가 올바르지 않아요. 메일의 링크를 다시 눌러 주세요.'; return; }
  try {
    const res = await fetch('/api/auth/email/verify?token=' + encodeURIComponent(verificationToken));
    const body = await res.json().catch(() => ({}));
    msg.textContent = res.ok
      ? '이메일 인증이 끝났어요. 학습 화면으로 돌아가 가입을 마쳐 주세요.'
      : (body.message || '인증하지 못했어요. 링크가 만료됐거나 이미 쓰였을 수 있어요.');
  } catch (e) {
    msg.textContent = '서버에 연결하지 못했어요. 잠시 뒤 다시 눌러 주세요.';
  }
})();
</script>
</body>
</html>
```

`PostForgeAuthorizationRules`의 `PUBLIC` 배열에서 `"/auth.js",` 다음 줄에 `"/verify-email.html",`을 넣는다.

`app/src/main/resources/application.yml`의 인증 링크:

```yaml
  email:
    verification-base-url: ${app.url.frontend}/verify-email.html
```

Run: `./gradlew :app:test --tests dev.iamrat.app.config.security.SecurityConfigRegressionTest`
Expected: PASS

- [ ] **Step 3: 가입 창을 더한다**

`app/src/main/resources/static/index.html`
- `</dialog>`로 끝나는 로그인 창 바로 아래에 가입 창을 넣는다.

```html
<dialog id="signupDlg">
  <h3>회원가입</h3>
  <form id="mailForm" class="stack">
    <p class="muted" style="margin:0">1. 이메일로 받은 인증 링크를 눌러 주세요.</p>
    <input type="email" id="suEmail" placeholder="이메일" autocomplete="email" required>
    <button class="btn" type="submit">인증 메일 보내기</button>
  </form>
  <form id="signupForm" class="stack" style="margin-top:1rem">
    <p class="muted" style="margin:0">2. 링크를 누른 뒤 가입을 마쳐 주세요.</p>
    <input type="text" id="suUser" placeholder="아이디 (영문·숫자 4~20자)" autocomplete="username" required minlength="4" maxlength="20" pattern="[A-Za-z0-9]+">
    <input type="password" id="suPass" placeholder="비밀번호 (8자 이상, 대·소문자·숫자·@$!%*?&)" autocomplete="new-password" required minlength="8">
    <input type="text" id="suNick" placeholder="닉네임 (2~20자)" required minlength="2" maxlength="20">
    <button class="btn primary" type="submit">가입하기</button>
    <button class="btn" type="button" onclick="signupDlg.close()">닫기</button>
  </form>
</dialog>
```

- CSS 끝(`@media (prefers-reduced-motion…)` 앞)에 한 줄을 넣는다.

```css
input[type=email]{font-family:var(--sans);font-size:.9rem;border:1px solid var(--rule);background:var(--surface);color:var(--ink);border-radius:3px;padding:.55rem .7rem;width:100%}
```

- `renderAuth`의 로그아웃 상태 분기:

```js
    el.innerHTML = `<button class="btn" id="signupBtn">가입</button><button class="btn primary" id="loginBtn">로그인</button>`;
    $('#signupBtn').onclick = () => signupDlg.showModal();
    $('#loginBtn').onclick = () => loginDlg.showModal();
```

- 로그인 폼 처리기 아래에 두 처리기를 넣는다.

```js
$('#mailForm').addEventListener('submit', async e => {
  e.preventDefault();
  try {
    await post('/api/auth/email/send', { email: $('#suEmail').value });
    toast('인증 메일을 보냈어요. 메일함을 확인해 주세요');
  } catch(err){ toast(err.message); }
});
$('#signupForm').addEventListener('submit', async e => {
  e.preventDefault();
  const username = $('#suUser').value, password = $('#suPass').value;
  try {
    await post('/api/auth/register', { username, password, email: $('#suEmail').value, nickname: $('#suNick').value });
    await login(username, password);
    signupDlg.close(); toast('가입했어요');
  } catch(err){ toast(err.message); }
});
```

- `route`의 로그인 전 안내:

```js
    $('#app').innerHTML = `<div class="empty">로그인하면 내가 올린 문서로 문제를 풀 수 있어요.<br><br>
      <button class="btn" onclick="signupDlg.showModal()">가입</button>
      <button class="btn primary" onclick="loginDlg.showModal()">로그인</button></div>`;
```

- [ ] **Step 4: 신고 연락처를 공지한다(사용자 입력 필요)**

사용자에게 화면에 공개할 신고·문의 연락처를 묻는다. 메일 주소나 폼 주소 같은 값이다.
- 값을 받기 전에는 이 Step과 커밋을 진행하지 않는다.
- 받은 값은 `CONTACT`라고 부른다. 아래 HTML에 넣을 때는 `&`, `<`, `>`를 escape한다.

`index.html`의 `</div>`(`.wrap` 끝) 바로 아래에 넣는다.

```html
<footer class="wrap muted" style="padding-bottom:2rem">
  올린 문서는 올린 사람만 봅니다. 저작권 침해 신고·문의: CONTACT
</footer>
```

- [ ] **Step 5: 화면 코드를 문법 검사한다**

```bash
node -e "const fs=require('fs');for(const f of ['index.html','verify-email.html']){const h=fs.readFileSync('app/src/main/resources/static/'+f,'utf8');const m=[...h.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(x=>x[1]).join('\n');new Function(m);console.log(f+' script OK')}"
```

Expected: `index.html script OK`, `verify-email.html script OK`

- [ ] **Step 6: 로컬에서 가입 흐름을 끝까지 해 본다**

4단계 Task 12 Step 4처럼 8081로 띄운다. 인증 링크가 8081 화면을 가리키도록 `APP_FRONTEND_BASE_URL`을 덮는다.

```bash
./gradlew :app:bootJar -PexcludeTags=integration
java -jar app/build/libs/app.jar \
  --spring.config.import='optional:file:/Users/rat/IdeaProjects/post-forge/.env.local[.properties]' \
  --POSTGRES_DB=postforge_study --server.port=8081 --spring.data.redis.database=1 \
  --APP_FRONTEND_BASE_URL=http://localhost:8081 > /tmp/postforge-8081.log 2>&1 &
until curl -sf localhost:8081/actuator/health >/dev/null; do sleep 2; done; echo up
```

1. 브라우저에서 `http://localhost:8081/`을 연다. "가입"을 누르고 `signup-check@test.local`로 인증 메일을 보낸다.
2. Mailpit(`http://localhost:8025`)에서 메일을 열고 링크를 누른다.
   - 링크가 `http://localhost:8081/verify-email.html?token=…`인지 본다.
   - 화면에 "이메일 인증이 끝났어요"가 나오는지 본다.
3. 학습 화면으로 돌아가 아이디 `signupcheck`, 비밀번호 `Signup12!`, 닉네임 `가입확인`으로 가입한다. 가입하면 로그인 상태로 바뀌어야 한다.

Expected: 세 단계가 모두 위대로 된다. 확인이 끝나면 앱을 끈다.

```bash
pkill -f 'server.port=8081'
```

- [ ] **Step 7: 문서를 고친다**

`README.md`
- `## Local Run` 절 끝(`인증 메일은 실제로 발송되지 않고 [Mailpit]…` 문단 뒤)에 문단을 넣는다.

```markdown
가입은 화면의 "가입" 창에서 한다. 인증 메일의 링크는 `{APP_FRONTEND_BASE_URL}/verify-email.html?token=…`이고, 이 화면이 `GET /api/auth/email/verify`로 토큰을 확인한다. 학습 화면과 API가 같은 앱이므로 `APP_FRONTEND_BASE_URL`은 이 앱의 주소로 둔다.
```

- `## Docker And Deployment` 절 끝에 문단을 넣는다.

```markdown
학습 앱은 `release/postforge`의 기술 블로그 앱과 DB를 따로 쓴다. `V0002`가 게시판 표를 지우므로 같은 DB를 쓰면 블로그 데이터가 사라진다. 운영 `APP_FRONTEND_BASE_URL`은 학습 앱 주소여야 인증 메일 링크가 열린다. 화면 아래의 신고 연락처는 저작권 침해 신고를 받는 곳이다. 신고가 오면 해당 문서를 지운다.
```

`docs/policy.md`의 `## AI Cost` 바로 앞에 절을 넣는다. spec의 "저작권과 개인정보 조건"을 프로젝트 규칙으로 남기는 것이다.

```markdown
## Uploaded Content

> Current: 사용자가 올린 문서와 그 문서로 만든 문제는 올린 사람만 본다.

- 공유·공개 기능을 두지 않는다. 링크 공유도, 다른 서비스(기술 블로그 등)로 옮기는 기능도 만들지 않는다.
- 서비스가 자료를 가져오지 않는다. URL로 가져오기 기능을 만들지 않는다.
- 업로드 화면에 개인 학습용이라는 고지를 띄운다.
- 화면 아래에 저작권 침해 신고 연락처를 공지하고, 신고가 오면 해당 문서를 지운다.
- 운영자는 사용자 문서를 데모나 학습 데이터 같은 다른 용도로 쓰지 않는다.
- LLM은 직접 띄운 것만 쓴다. 외부 LLM API로 바꾸려면 이 절부터 다시 정한다.
- 원본 파일은 저장하지 않는다. 뽑은 글자와 문제만 남긴다.

```

`docs/api/README.md` Auth 절의 `GET /api/auth/email/verify` 행에서 Parameters 칸 끝에 문장을 붙인다.

```markdown
 인증 메일의 링크는 정적 화면 `/verify-email.html?token=…`을 열고, 그 화면이 이 API를 부른다
```

- [ ] **Step 8: 전체 테스트를 돌리고 커밋한다**

Run: `./gradlew test`
Expected: PASS

```bash
git add app/src/main/resources/static/verify-email.html app/src/main/resources/static/index.html \
  app/src/main/resources/application.yml \
  app/src/main/java/dev/iamrat/app/config/security/PostForgeAuthorizationRules.java \
  app/src/test/java/dev/iamrat/app/config/security/SecurityConfigRegressionTest.java \
  README.md docs/api/README.md docs/policy.md
git commit -F - <<'EOF'
feat(auth): 가입 창과 이메일 인증 화면 추가

- 학습 화면에 이메일 인증 메일 보내기와 가입 창 추가
- 인증 메일 링크가 여는 verify-email.html 추가, 공개 경로에 등록
- 인증 링크 경로를 없는 /email/verify에서 /verify-email.html로 변경
- 화면 아래에 저작권 침해 신고 연락처 공지
- README에 배포 시 DB 분리와 프런트 주소 조건 기록
- 정책 문서에 올린 문서의 공유·수집·고지·신고 규칙 기록
EOF
```

---

## 남은 사용자 결정

이 계획 밖의 일이다. 실행 담당이 하지 않는다.
- 운영 서버 배포: 운영 설정 세 파일, DB 재생성, 이미지 빌드. 메모리 규칙에 따라 사용자가 한다.
- stash `2cc9f1ce` 정리: 4단계가 끝났으니 버려도 된다. 사용자가 말할 때만 지운다.
