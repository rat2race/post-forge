# 학습 플랫폼 단순 흐름 4단계: 풀기·히스토리·화면 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 사용자가 문제에 답하면 정답 용어와 비교해 채점하고 틀린 문제를 남긴다. 히스토리에는 문서마다 날짜·제목·틀린 문제 수를 보이고, 복습하기 버튼으로 남은 문제를 다시 풀게 한다. 화면은 한 쪽(`index.html`)으로 만든다.

**Architecture:**
- `StudyQuestion`에 `solved`·`wrongCount`를 더한다(V0005).
- 새 `StudyPracticeService.answer`가 채점한다. LLM 없이 `AnswerMatcher`만 쓴다.
- 히스토리 목록은 문서별 문제 수를 한 번의 그룹 쿼리로 센다.
- 상세 응답은 본문과 정답·근거를 숨긴다.
- 삭제는 외래 키 CASCADE에 맡긴다.
- 화면은 정적 HTML/JS 한 장이다. 올리기, 히스토리, 문서, 풀기가 들어간다.

**Tech Stack:** Java 21, Spring Boot 3.5.14, Spring Data JPA, Flyway, PostgreSQL 18(Testcontainers), JUnit 5, AssertJ, 정적 HTML/JS, 화면 확인은 headless Chromium(playwright-core)

**Spec:** `docs/superpowers/specs/2026-10-19-study-simple-flow-design.md`

**선행:** 1~3단계 계획이 끝나 있어야 한다. 코드 조각은 3단계가 끝난 모양을 기준으로 한다.
- `QuestionDraft(question, answer, evidence)`
- `StudyQuestion`에 `answer`가 있다.
- `StudySourceService.QuestionView(id, question, answer, evidence)`
- `SourceDetail(id, title, content, questionStatus, draftedQuestionCount, discardedQuestionCount, extractionNotes, questions, emptyReason, createdAt)`
- `FakeStudyAssistant`에 `drafts`·`lastContent`가 있다.

## Global Constraints

- 작업 브랜치는 `release/postforge-study`다. push하지 않는다.
- 커밋 메시지 형식:
  - 첫 줄은 한국어로 `type(scope): 요약`이다.
  - 빈 줄 하나를 두고 `- ` 목록을 쓴다. 한 줄에 변경점 하나다.
  - `Co-Authored-By` 줄은 넣지 않는다.
- 동작을 바꾸면 그 동작을 설명하는 문서를 같은 커밋에서 고친다.
- V0000은 고치지 않는다. 마이그레이션 헤더는 Owner·Purpose·Tables·Compatibility·Rollback·Verification이고, 표 이름에 `public.`을 붙인다.
- `ddl-auto=validate`, 테스트는 Docker(Testcontainers)가 필요하다.
- 채점·히스토리·복습 경로는 LLM을 부르지 않는다. 이 경로의 서비스는 `StudyAssistant`를 갖지 않는다.
- 남의 문서와 문제는 404로 숨긴다.
- spec에서 그대로 가져올 화면 문구:
  - 고지: "개인 학습용이에요. 올린 문서와 문제는 나만 볼 수 있고, 다른 사람에게 공유되지 않아요."
  - 안내: "PDF의 표는 줄글로 풀릴 수 있어요"
  - 상한 안내: 20MB·300쪽
- 답은 200자 이하다. 비어 있으면 "모르겠어요"로 보고 틀림 처리한다.

## File Structure

- 만듦:
  - `app/src/main/resources/db/migration/V0005__study_solve_state.sql`
  - `study/src/main/java/dev/iamrat/study/application/StudyPracticeService.java`: 채점
- 고침:
  - study: `StudyQuestion`(solved·wrongCount·submit), `StudyQuestionRepository`(소유자 조회·문서별 개수), `StudySourceService`(목록 개수·상세 모양·삭제·생성 중 삭제 처리), `StudyController`(답·삭제), `StudyErrorCode`, `AnswerMatcher`(사용자 작성 지점), `StudyFlowTest`, `FakeStudyAssistant`
  - 화면: `app/src/main/resources/static/index.html`(새로 씀), `app/src/main/resources/static/auth.js`(FormData·DELETE)
- 문서: `README.md`, `docs/api/README.md`, `docs/architecture/flows.md`, `docs/policy.md`, `docs/database/schema-ownership.md`

---

### Task 10: 답 채점과 틀린 문제 남기기 (V0005)

**Files:**
- 만듦: `V0005__study_solve_state.sql`, `StudyPracticeService.java`
- 고침: `StudyQuestion`, `StudyQuestionRepository`, `StudyController`, `StudyErrorCode`, `AnswerMatcher`(사용자 작성 단계), `StudyFlowTest`, `FakeStudyAssistant`
- 문서: `README.md`, `docs/api/README.md`, `docs/architecture/flows.md`, `docs/policy.md`, `docs/database/schema-ownership.md`

**Interfaces:**
- Consumes: `AnswerMatcher.matches(String, String)`, `StudyQuestion.getAnswer()`, `getEvidence()`(3단계)
- Produces:
  - `StudyQuestion.submit(String input) -> boolean`
  - `StudyQuestion.isSolved()`, `getWrongCount()`
  - `StudyPracticeService.answer(Long ownerAccountId, Long questionId, String input) -> AnswerResult`
  - `StudyPracticeService.AnswerResult(boolean correct, String answer, String evidence, int wrongCount)`
  - `POST /api/study/questions/{questionId}/answers`
  - `StudyErrorCode.QUESTION_NOT_FOUND`, `StudyErrorCode.ALREADY_SOLVED`
  - `StudyQuestionRepository.findByIdAndOwnerAccountId(Long id, Long ownerAccountId)`
  - `FakeStudyAssistant.calls`

- [ ] **Step 1: 채점 테스트를 쓴다**

`study/src/test/java/dev/iamrat/study/application/FakeStudyAssistant.java`의 `draftQuestions`가 호출 수를 세게 한다.

```java
/** LLM 대신 테스트가 정한 답을 돌려준다. 빈 목록은 LLM 장애와 같다. */
class FakeStudyAssistant implements StudyAssistant {

    List<QuestionDraft> drafts = List.of();
    String lastContent;
    // 풀기·히스토리 경로에 LLM 호출이 섞이지 않았는지 세기 위한 수.
    int calls;

    @Override
    public List<QuestionDraft> draftQuestions(String content, int limit) {
        calls++;
        lastContent = content;
        return drafts;
    }
}
```

`StudyFlowTest`
- 필드에 `@Autowired private StudyPracticeService practice;`를 더한다.
- import에 `dev.iamrat.study.application.StudyPracticeService.AnswerResult`와 `java.util.concurrent.{Callable, CountDownLatch, ExecutorService, Executors, Future}`를 더한다.
- 아래 도우미와 테스트들을 더한다.

```java
    private static final QuestionDraft COMMITTED =
        new QuestionDraft("무엇을 읽나요?", "커밋된 데이터", "커밋된 데이터만 읽는다");

    private Long firstQuestionId(Long sourceId) {
        return sources.get(me, sourceId).questions().get(0).id();
    }

    @Test
    @DisplayName("틀리면 틀린 횟수가 오르고 남으며, 맞히면 풀린다. 맞든 틀리든 정답과 근거를 돌려준다")
    void wrongAnswerStaysAndRightAnswerSolves() {
        assistant.drafts = List.of(COMMITTED);
        Long questionId = firstQuestionId(sources.create(me, "격리 수준", CONTENT));

        AnswerResult wrong = practice.answer(me, questionId, "모든 데이터");
        AnswerResult right = practice.answer(me, questionId, "커밋된  데이터");

        assertThat(wrong.correct()).isFalse();
        assertThat(wrong.answer()).isEqualTo("커밋된 데이터");
        assertThat(wrong.evidence()).isEqualTo("커밋된 데이터만 읽는다");
        assertThat(wrong.wrongCount()).isEqualTo(1);
        assertThat(right.correct()).isTrue();
        assertThat(right.wrongCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("빈 답(모르겠어요)과 문서에 없는 표기는 틀린 것으로 본다")
    void blankAndSynonymAreWrong() {
        assistant.drafts = List.of(COMMITTED);
        Long questionId = firstQuestionId(sources.create(me, "격리 수준", CONTENT));

        assertThat(practice.answer(me, questionId, "").correct()).isFalse();
        assertThat(practice.answer(me, questionId, "committed data").correct()).isFalse();
    }

    @Test
    @DisplayName("이미 맞힌 문제에 다시 내면 거절한다")
    void solvedQuestionRejectsAnotherAnswer() {
        assistant.drafts = List.of(COMMITTED);
        Long questionId = firstQuestionId(sources.create(me, "격리 수준", CONTENT));
        practice.answer(me, questionId, "커밋된 데이터");

        assertThatThrownBy(() -> practice.answer(me, questionId, "커밋된 데이터"))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.ALREADY_SOLVED);
    }

    @Test
    @DisplayName("남의 문제에는 답할 수 없다")
    void othersQuestionIsHidden() {
        assistant.drafts = List.of(COMMITTED);
        Long questionId = firstQuestionId(sources.create(me, "격리 수준", CONTENT));
        long other = ACCOUNTS.incrementAndGet();

        assertThatThrownBy(() -> practice.answer(other, questionId, "커밋된 데이터"))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.QUESTION_NOT_FOUND);
    }

    @Test
    @DisplayName("같은 문제를 동시에 두 번 제출해도 한 번만 반영된다")
    void concurrentDuplicateAnswerIsAppliedOnce() throws Exception {
        assistant.drafts = List.of(COMMITTED);
        Long questionId = firstQuestionId(sources.create(me, "격리 수준", CONTENT));
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> submit = () -> {
            start.await();
            try {
                practice.answer(me, questionId, "커밋된 데이터");
                return true;
            } catch (RuntimeException rejected) {
                return false;
            }
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(submit);
            Future<Boolean> second = pool.submit(submit);
            start.countDown();

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
        assertThat(questionRepository.findById(questionId).orElseThrow().isSolved()).isTrue();
    }

    @Test
    @DisplayName("답하기는 LLM을 부르지 않는다")
    void answeringNeverCallsLlm() {
        assistant.drafts = List.of(COMMITTED);
        Long questionId = firstQuestionId(sources.create(me, "격리 수준", CONTENT));
        int before = assistant.calls;

        practice.answer(me, questionId, "모든 데이터");
        practice.answer(me, questionId, "커밋된 데이터");

        assertThat(assistant.calls).isEqualTo(before);
    }
```

- [ ] **Step 2: 실패를 확인한다**

Run: `./gradlew :study:compileTestJava`
Expected: FAIL(`StudyPracticeService`가 없다)

- [ ] **Step 3: 마이그레이션과 엔티티를 바꾼다**

`app/src/main/resources/db/migration/V0005__study_solve_state.sql`:

```sql
-- Owner: study
-- Purpose: 풀기 상태를 남긴다. 맞히면 solved, 틀릴 때마다 wrong_count를 올린다(ADR-009).
-- Tables: study_questions(solved, wrong_count 추가)
-- Compatibility: 기존 문제는 안 푼 상태(false, 0)로 시작한다.
-- Rollback: 두 열을 지운다.
-- Verification: 빈 DB에 V0000~V0005를 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

ALTER TABLE public.study_questions
    ADD COLUMN solved boolean DEFAULT false NOT NULL,
    ADD COLUMN wrong_count integer DEFAULT 0 NOT NULL;
```

`study/src/main/java/dev/iamrat/study/domain/StudyQuestion.java`
- `evidence` 필드 바로 아래에 두 필드를 넣는다.

```java
    // 맞히면 true. 못 맞힌 문제는 맞힐 때까지 복습하기에 남는다.
    @Column(nullable = false)
    private boolean solved;

    @Column(nullable = false)
    private int wrongCount;
```

- `@Version` 위 주석을 이렇게 바꾼다.

```java
    // 같은 문제를 동시에 두 번 제출하면 늦게 커밋하는 쪽이 실패한다.
```

- `create` 아래에 메서드를 더한다.

```java
    /** 정답 용어와 비교해 채점한다. 맞히면 끝나고, 틀리면 틀린 횟수만 오른다. 이미 맞힌 문제는 다시 받지 않는다. */
    public boolean submit(String input) {
        if (solved) {
            throw new CustomException(StudyErrorCode.ALREADY_SOLVED);
        }
        boolean correct = AnswerMatcher.matches(input, answer);
        if (correct) {
            solved = true;
        } else {
            wrongCount++;
        }
        return correct;
    }
```

`study/src/main/java/dev/iamrat/study/support/error/StudyErrorCode.java`의 enum 값 목록 끝에 둘을 더한다(앞 값 끝의 `;`를 `,`로 바꾼다).

```java
    QUESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다"),
    ALREADY_SOLVED(HttpStatus.CONFLICT, "이미 맞힌 문제예요");
```

`study/src/main/java/dev/iamrat/study/domain/StudyQuestionRepository.java`에 메서드를 더하고 import에 `java.util.Optional`을 더한다.

```java
    Optional<StudyQuestion> findByIdAndOwnerAccountId(Long id, Long ownerAccountId);
```

- [ ] **Step 4: 채점 서비스와 엔드포인트를 만든다**

`study/src/main/java/dev/iamrat/study/application/StudyPracticeService.java`:

```java
package dev.iamrat.study.application;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.domain.StudyQuestion;
import dev.iamrat.study.domain.StudyQuestionRepository;
import dev.iamrat.study.support.error.StudyErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 문제 풀기. 채점은 정답 용어와 비교만 하고, 이 서비스는 StudyAssistant를 갖지 않아 LLM을 부를 수 없다. */
@Service
@RequiredArgsConstructor
public class StudyPracticeService {

    public record AnswerResult(boolean correct, String answer, String evidence, int wrongCount) {
    }

    private final StudyQuestionRepository questionRepository;

    @Transactional
    public AnswerResult answer(Long ownerAccountId, Long questionId, String input) {
        StudyQuestion question = questionRepository.findByIdAndOwnerAccountId(questionId, ownerAccountId)
            .orElseThrow(() -> new CustomException(StudyErrorCode.QUESTION_NOT_FOUND));
        boolean correct = question.submit(input);
        return new AnswerResult(correct, question.getAnswer(), question.getEvidence(), question.getWrongCount());
    }
}
```

`study/src/main/java/dev/iamrat/study/presentation/StudyController.java`
- 필드: `private final StudyPracticeService practiceService;`
- record:

```java
    public record AnswerRequest(
        @Size(max = 200, message = "답은 200자 이하여야 합니다")
        String answer
    ) {
    }
```

- 메서드:

```java
    @PostMapping("/questions/{questionId:\\d+}/answers")
    public AnswerResult answer(
        @PathVariable Long questionId,
        @RequestBody @Valid AnswerRequest request,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        return practiceService.answer(user.getAccountId(), questionId, request.answer());
    }
```

- import: `dev.iamrat.study.application.StudyPracticeService`, `dev.iamrat.study.application.StudyPracticeService.AnswerResult`

- [ ] **Step 5: 테스트를 돌린다**

Run: `./gradlew :study:test`
Expected: PASS

- [ ] **Step 6: 사용자 작성 — 조사 처리**

spec과 메모리에 남은 선택이다: "격리 수준이"처럼 조사가 붙은 답을 맞다고 볼지. 사용자에게 두 안을 보이고 고르게 한다. 고르지 않으면 B(지금 동작)를 둔다.
- **A. 끝에 붙은 조사 하나는 허용한다.** 정규화한 답이 정답으로 시작하고, 남은 꼬리가 조사 목록에 있으면 맞다.
- **B. 조사를 허용하지 않는다.** 정확히 같을 때만 맞다. "문서에 나온 단어가 아니면 틀린다"는 원칙을 가장 엄하게 읽는 안이다.

A를 고르면 `AnswerMatcherTest`에 테스트를 먼저 더한다.

```java
    @Test
    @DisplayName("답 끝에 붙은 조사 하나는 허용하고, 다른 말이 붙으면 틀리다")
    void allowsOneTrailingParticle() {
        assertThat(AnswerMatcher.matches("격리 수준이", "격리 수준")).isTrue();
        assertThat(AnswerMatcher.matches("격리 수준에서", "격리 수준")).isTrue();
        assertThat(AnswerMatcher.matches("격리 수준 정리", "격리 수준")).isFalse();
    }
```

그다음 사용자가 `AnswerMatcher.matches`를 직접 쓴다. 이 메서드는 5~10줄이다. 참고할 구현:

```java
    // 정답 끝에 붙을 수 있는 조사. 긴 것부터 비교할 필요는 없다(꼬리 전체가 목록에 있어야 한다).
    private static final Set<String> PARTICLES = Set.of(
        "은", "는", "이", "가", "을", "를", "의", "에", "로", "와", "과", "도", "만",
        "에서", "으로", "에게", "부터", "까지", "처럼", "보다", "이다", "입니다");

    public static boolean matches(String input, String answer) {
        String expected = normalize(answer);
        if (expected.isEmpty()) {
            return false;
        }
        String given = normalize(input);
        return given.equals(expected)
            || given.startsWith(expected) && PARTICLES.contains(given.substring(expected.length()));
    }
```

B를 고르면 코드를 바꾸지 않는다. 대신 `AnswerMatcherTest`에 지금 동작을 고정하는 테스트를 하나 더한다.

```java
    @Test
    @DisplayName("조사가 붙은 답은 문서의 용어가 아니므로 틀리다")
    void rejectsTrailingParticle() {
        assertThat(AnswerMatcher.matches("격리 수준이", "격리 수준")).isFalse();
    }
```

Run: `./gradlew :study:test --tests 'dev.iamrat.study.domain.AnswerMatcherTest'`
Expected: PASS

- [ ] **Step 7: 문서를 고친다**

`README.md`의 학습 행 끝에 `, 풀기·채점(정답 용어 비교, LLM 없음)`을 더한다.

`docs/api/README.md` Study 절
- 엔드포인트 표에 행을 더한다.
  ```markdown
  | `POST /api/study/questions/{questionId}/answers` | USER | body `AnswerRequest` — 내 답 | `200 AnswerResult`; 맞든 틀리든 정답·근거를 준다 | 이미 맞힌 문제 `409 ALREADY_SOLVED`; 동시 제출의 패자 `409 CONCURRENT_MODIFICATION`; 남의 문제·없는 문제 `404 QUESTION_NOT_FOUND` |
  ```
- 요청 DTO 표에 행을 더한다.
  ```markdown
  | `AnswerRequest.answer` | 200자 이하, 선택. 비어 있으면 틀림 | 정답 용어와 비교할 내 답 |
  ```
- 응답 DTO 표에 행을 더한다.
  ```markdown
  | `AnswerResult` | `correct`, `answer`(정답 용어), `evidence`(근거 문장), `wrongCount`(이 문제를 틀린 횟수) |
  ```
- 규칙 표에 행을 더한다. 6단계에서 A를 골랐다면 `조사` 문장은 "끝에 붙은 조사 하나는 허용한다"로 쓴다.
  ```markdown
  | 채점 | 답과 정답 용어를 NFC로 맞추고 공백을 모두 지우고 소문자로 바꿔 같으면 맞다. 문서에 나온 용어가 아닌 답(동의어·약어·다른 표기)은 틀리다. 조사가 붙은 답은 틀리다. 맞으면 `solved`, 틀리면 `wrongCount`가 오른다. LLM을 부르지 않는다 |
  | 중복·동시 제출 | 이미 맞힌 문제는 받지 않는다(`409 ALREADY_SOLVED`). 동시에 들어온 두 제출은 `@Version`으로 한 번만 반영한다 |
  ```

`docs/architecture/flows.md`의 Study 절 그림 아래에 한 줄을 더한다.

```text
풀기: 답 -> 정답 용어 비교(AnswerMatcher) -> 맞힘(solved) / 틀림(wrong_count+1)   (LLM 없음)
```

같은 절에 한 항목을 더한다.

```markdown
- 풀기는 `StudyPracticeService`가 맡는다. 이 서비스는 `StudyAssistant`를 갖지 않아 LLM을 부를 수 없다. 같은 문제의 동시 제출은 `StudyQuestion`의 `@Version`으로 한 번만 반영하고, 이미 맞힌 문제는 `409 ALREADY_SOLVED`로 거절한다.
```

`docs/policy.md` AI Cost 절
- Current Invariants에 한 항목을 더한다.
  ```markdown
  - 풀기·채점은 정답 용어와 결정적으로 비교한다. AI를 호출하지 않는다.
  ```
- Current AI Boundary에 `- DB 조회`를 `- DB 조회와 채점(정답 용어 비교)`로 바꾼다.

`docs/database/schema-ownership.md`
- `study_questions` 행 끝에 `` `solved`·`wrong_count` 풀기 상태 ``를 더한다.
- 마이그레이션 문단에 `` `V0005`는 풀기 상태를 더했다. ``를 붙인다.

- [ ] **Step 8: 전체 테스트를 돌리고 커밋한다**

Run: `./gradlew test`
Expected: PASS

```bash
git add -A
git commit -F - <<'EOF'
feat(study): 정답 용어로 채점하고 틀린 문제 남기기

- V0005로 solved·wrong_count 열 추가
- 답 엔드포인트와 StudyPracticeService 추가, LLM 없이 AnswerMatcher로 채점
- 이미 맞힌 문제는 409, 동시 제출은 @Version으로 한 번만 반영
- API·흐름·정책·스키마 문서 갱신
EOF
```

---

### Task 11: 히스토리 개수, 상세 숨김, 문서 삭제

**Files:**
- 고침: `StudyQuestionRepository`, `StudySourceService`, `StudyController`, `StudyFlowTest`
- 문서: `docs/api/README.md`, `docs/policy.md`, `docs/architecture/flows.md`

**Interfaces:**
- Consumes: Task 10의 `StudyQuestion.isSolved()`, `getWrongCount()`. 3단계의 외래 키 CASCADE(V0004).
- Produces:
  - `StudySourceService.SourceSummary(Long id, String title, String questionStatus, int questionCount, int unsolvedCount, int wrongCount, LocalDateTime createdAt)`
  - `StudySourceService.SourceDetail(Long id, String title, String questionStatus, int draftedQuestionCount, int discardedQuestionCount, List<String> extractionNotes, List<QuestionView> questions, String emptyReason, LocalDateTime createdAt)`(본문 없음)
  - `StudySourceService.QuestionView(Long id, String question, boolean solved, int wrongCount)`
  - `StudySourceService.delete(Long ownerAccountId, Long sourceId)`
  - `DELETE /api/study/sources/{sourceId}` → 204

- [ ] **Step 1: 테스트를 쓴다**

`StudyFlowTest`
- `QuestionView::answer`를 쓰던 두 곳을 저장소 조회로 바꾼다. 상세가 더는 정답을 주지 않는다.
  - `keepsOnlyQuestionsWithVerbatimEvidence`
  - `longSourceSendsPickedTextButVerifiesAgainstWholeContent`
- import에 `dev.iamrat.study.domain.StudyQuestion`과 `dev.iamrat.study.application.StudySourceService.SourceSummary`를 더한다.

```java
        assertThat(questionRepository.findBySourceIdOrderById(sourceId))
            .extracting(StudyQuestion::getAnswer).containsExactly("커밋된 데이터");
```

```java
        assertThat(questionRepository.findBySourceIdOrderById(sourceId))
            .extracting(StudyQuestion::getAnswer).containsExactly("여기");
```

2단계에서 더한 `createsDocumentFromFile`은 `detail.content()`를 쓴다. 상세가 더는 본문을 주지 않으므로 그 줄을 저장소 조회로 바꾼다.

```java
        assertThat(sourceRepository.findById(sourceId).orElseThrow().getContent()).contains("커밋된 데이터만 읽는다");
```

아래 테스트들을 더한다.

```java
    private static final QuestionDraft SNAPSHOT =
        new QuestionDraft("문장마다 무엇을 새로 쓰나요?", "스냅샷", "문장마다 새 스냅샷을 쓴다");

    @Test
    @DisplayName("히스토리는 문서마다 문제 수, 못 맞힌 수, 그중 틀린 적 있는 수를 센다")
    void historyCountsUnsolvedAndWrong() {
        assistant.drafts = List.of(COMMITTED, SNAPSHOT);
        Long sourceId = sources.create(me, "격리 수준", CONTENT);
        Long first = firstQuestionId(sourceId);

        practice.answer(me, first, "모든 데이터");
        SourceSummary afterWrong = sources.list(me).get(0);
        practice.answer(me, first, "커밋된 데이터");
        SourceSummary afterRight = sources.list(me).get(0);

        assertThat(afterWrong.questionCount()).isEqualTo(2);
        assertThat(afterWrong.unsolvedCount()).isEqualTo(2);
        assertThat(afterWrong.wrongCount()).isEqualTo(1);
        assertThat(afterRight.unsolvedCount()).isEqualTo(1);
        assertThat(afterRight.wrongCount()).isZero();
    }

    @Test
    @DisplayName("문제가 없는 문서도 히스토리에 0개로 나온다")
    void historyShowsDocumentWithoutQuestions() {
        sources.create(me, "메모", "짧은 메모");

        assertThat(sources.list(me)).singleElement()
            .satisfies(summary -> assertThat(summary.questionCount()).isZero());
    }

    @Test
    @DisplayName("상세는 문제마다 풀었는지와 틀린 횟수만 주고, 정답과 근거는 주지 않는다")
    void detailShowsSolveStateOnly() {
        assistant.drafts = List.of(COMMITTED);
        Long sourceId = sources.create(me, "격리 수준", CONTENT);
        practice.answer(me, firstQuestionId(sourceId), "모든 데이터");

        assertThat(sources.get(me, sourceId).questions()).singleElement()
            .satisfies(view -> {
                assertThat(view.solved()).isFalse();
                assertThat(view.wrongCount()).isEqualTo(1);
            });
    }

    @Test
    @DisplayName("문서를 지우면 그 문제도 함께 지워지고, 남의 문서는 지울 수 없다")
    void deleteRemovesDocumentAndQuestions() {
        assistant.drafts = List.of(COMMITTED);
        Long sourceId = sources.create(me, "격리 수준", CONTENT);
        long other = ACCOUNTS.incrementAndGet();

        assertThatThrownBy(() -> sources.delete(other, sourceId))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.SOURCE_NOT_FOUND);

        sources.delete(me, sourceId);

        assertThat(sourceRepository.findById(sourceId)).isEmpty();
        assertThat(questionRepository.findBySourceIdOrderById(sourceId)).isEmpty();
    }

    @Test
    @DisplayName("생성 중에 문서를 지우면 생성 작업은 오류 없이 끝나고 문제를 남기지 않는다")
    void deletingDuringGenerationEndsQuietly() {
        assistant.drafts = List.of(COMMITTED);
        List<Runnable> queued = new ArrayList<>();
        StudySourceService queuedSources = newQueuedService(queued);
        Long sourceId = queuedSources.create(me, "격리 수준", CONTENT);

        sources.delete(me, sourceId);
        queued.forEach(Runnable::run);

        assertThat(questionRepository.findBySourceIdOrderById(sourceId)).isEmpty();
    }
```

`newQueuedService(queued)`는 테스트 클래스 안에 둔다. 생성자 인자는 2단계 Task 7이 바꾼 모양(`UploadedFileReader` 포함)과 같다. `duplicateGenerationJobsSaveQuestionsOnce` 안에 직접 쓰던 생성자 호출도 이 도우미로 옮긴다.

```java
    @Autowired private UploadedFileReader fileReader;

    private StudySourceService newQueuedService(List<Runnable> queued) {
        return new StudySourceService(
            sourceRepository, questionRepository, assistant, fileReader, transactionTemplate, queued::add, clock);
    }
```

`duplicateGenerationJobsSaveQuestionsOnce`도 `newQueuedService(queued)`를 쓰게 바꾼다.

import에 `dev.iamrat.study.infrastructure.extract.UploadedFileReader`를 더한다. 2단계에서 이미 있으면 그대로 둔다.

- [ ] **Step 2: 실패를 확인한다**

Run: `./gradlew :study:compileTestJava`
Expected: FAIL. `SourceSummary.questionCount()`, `QuestionView.solved()`, `sources.delete`가 없다.

- [ ] **Step 3: 문서별 개수 쿼리를 더한다**

`study/src/main/java/dev/iamrat/study/domain/StudyQuestionRepository.java`
- 메서드를 더한다.
- import에 `java.util.Collection`, `org.springframework.data.jpa.repository.Query`, `org.springframework.data.repository.query.Param`을 더한다.

```java
    /** 행: [문서 id(Long), 문제 수(Long), 못 맞힌 수(Long), 그중 틀린 적 있는 수(Long)] */
    @Query("select q.sourceId, count(q), "
        + "sum(case when q.solved = false then 1 else 0 end), "
        + "sum(case when q.solved = false and q.wrongCount > 0 then 1 else 0 end) "
        + "from StudyQuestion q where q.sourceId in :sourceIds group by q.sourceId")
    List<Object[]> countsBySource(@Param("sourceIds") Collection<Long> sourceIds);
```

- [ ] **Step 4: 목록·상세·삭제를 바꾼다**

`study/src/main/java/dev/iamrat/study/application/StudySourceService.java`
- 세 record:

```java
    public record SourceSummary(
        Long id,
        String title,
        String questionStatus,
        int questionCount,
        int unsolvedCount,
        int wrongCount,
        LocalDateTime createdAt
    ) {
    }

    public record SourceDetail(
        Long id,
        String title,
        String questionStatus,
        int draftedQuestionCount,
        int discardedQuestionCount,
        List<String> extractionNotes,
        List<QuestionView> questions,
        String emptyReason,
        LocalDateTime createdAt
    ) {
    }

    /** 정답과 근거는 답을 낸 뒤 채점 응답으로만 준다. */
    public record QuestionView(Long id, String question, boolean solved, int wrongCount) {
    }
```

- `list`:

```java
    @Transactional(readOnly = true)
    public List<SourceSummary> list(Long ownerAccountId) {
        List<StudySource> owned = sourceRepository.findByOwnerAccountIdOrderByIdDesc(ownerAccountId);
        Map<Long, long[]> counts = new HashMap<>();
        if (!owned.isEmpty()) {
            for (Object[] row : questionRepository.countsBySource(owned.stream().map(StudySource::getId).toList())) {
                counts.put((Long) row[0], new long[] {(Long) row[1], (Long) row[2], (Long) row[3]});
            }
        }
        return owned.stream().map(source -> {
            long[] count = counts.getOrDefault(source.getId(), new long[3]);
            return new SourceSummary(source.getId(), source.getTitle(), source.getQuestionStatus().name(),
                (int) count[0], (int) count[1], (int) count[2], source.getCreatedAt());
        }).toList();
    }
```

- `get`: 상세에서 본문을 빼고 `QuestionView`를 새 모양으로 만든다.

```java
    @Transactional(readOnly = true)
    public SourceDetail get(Long ownerAccountId, Long sourceId) {
        StudySource source = sourceRepository.getOwned(sourceId, ownerAccountId);
        List<QuestionView> questions = questionRepository.findBySourceIdOrderById(sourceId).stream()
            .map(question -> new QuestionView(
                question.getId(), question.getQuestion(), question.isSolved(), question.getWrongCount()))
            .toList();
        return new SourceDetail(source.getId(), source.getTitle(), source.getQuestionStatus().name(),
            source.getDraftedQuestionCount(), source.getDiscardedQuestionCount(), notesOf(source),
            questions, emptyReason(source, questions), source.getCreatedAt());
    }
```

`notesOf`는 2단계가 만든 도우미다(`extractionNotes`를 줄로 나눈 목록, 없으면 빈 목록). 2단계에서 다른 이름으로 만들었으면 그 이름을 쓴다.

- 삭제:

```java
    /** 문제는 외래 키(ON DELETE CASCADE)가 함께 지운다. 남의 문서는 404다. */
    @Transactional
    public void delete(Long ownerAccountId, Long sourceId) {
        sourceRepository.delete(sourceRepository.getOwned(sourceId, ownerAccountId));
    }
```

- `generateQuestions`의 트랜잭션 안 첫 두 줄을 바꾼다. 생성 중에 지워진 문서는 저장할 곳이 없으니 조용히 끝낸다.

```java
            StudySource managed = sourceRepository.findById(source.getId()).orElse(null);
            if (managed == null || managed.getQuestionStatus() != StudySource.QuestionStatus.GENERATING) {
                return;
            }
```

- import에 `java.util.HashMap`, `java.util.Map`을 더한다.

`StudyController`에 삭제 엔드포인트를 더한다. import는 `org.springframework.web.bind.annotation.DeleteMapping`이다.

```java
    @DeleteMapping("/sources/{sourceId:\\d+}")
    public ResponseEntity<Void> deleteSource(@PathVariable Long sourceId, @AuthenticationPrincipal UserPrincipal user) {
        sourceService.delete(user.getAccountId(), sourceId);
        return ResponseEntity.noContent().build();
    }
```

- [ ] **Step 5: 테스트를 돌린다**

Run: `./gradlew :study:test`
Expected: PASS

- [ ] **Step 6: 문서를 고친다**

`docs/api/README.md` Study 절
- 엔드포인트 표에 행을 더한다.
  ```markdown
  | `DELETE /api/study/sources/{sourceId}` | USER | path `sourceId` | `204 No Content`; 문서의 문제도 함께 지운다 | 남의 문서·없는 문서 `404 SOURCE_NOT_FOUND` |
  ```
- `GET /api/study/sources` 행의 Success를 `` `200 List<SourceSummary>` 최신순(히스토리) ``로 바꾼다.
- 응답 DTO 표의 세 행:
  ```markdown
  | `SourceSummary` | `id`, `title`, `questionStatus`, `questionCount`, `unsolvedCount`(아직 못 맞힌 수), `wrongCount`(그중 한 번 이상 틀린 수), `createdAt` |
  | `SourceDetail` | `id`, `title`, `questionStatus`, `draftedQuestionCount`, `discardedQuestionCount`, `extractionNotes`, `questions`, `emptyReason`, `createdAt`. 본문 글자와 정답·근거는 주지 않는다 |
  | `QuestionView` | `id`, `question`, `solved`, `wrongCount` |
  ```
- 규칙 표에 행을 더한다.
  ```markdown
  | 히스토리·복습 | 처음 풀기와 복습하기는 같은 화면이다. 그 문서의 `solved=false` 문제를 차례로 푼다. 맞힌 문제는 빠지고, 틀린 문제는 맞힐 때까지 남는다 |
  | 삭제 | 문서를 지우면 외래 키 CASCADE로 문제도 지운다. 생성 중에 지워지면 생성 작업은 저장 없이 끝난다 |
  ```

`docs/policy.md`의 `## Delete` 절, `### Visibility` 앞에 넣는다.

```markdown
### Study Document

- 문서 삭제는 올린 본인만 할 수 있다.
- 문서를 지우면 그 문서의 문제도 함께 물리 삭제한다.
- 원본 파일은 처음부터 저장하지 않는다. 남는 것은 뽑은 글자와 문제뿐이다.

```

`docs/architecture/flows.md`의 Study 절에 한 항목을 더한다.

```markdown
- 히스토리 목록은 문서별 문제 수·못 맞힌 수·틀린 적 있는 수를 그룹 쿼리 한 번으로 센다. 문서를 지우면 `study_questions`의 외래 키 CASCADE가 문제를 지운다.
```

- [ ] **Step 7: 전체 테스트를 돌리고 커밋한다**

Run: `./gradlew test`
Expected: PASS

```bash
git add -A
git commit -F - <<'EOF'
feat(study): 히스토리 개수와 문서 삭제 추가

- 목록에 문제 수·못 맞힌 수·틀린 적 있는 수를 그룹 쿼리로 추가
- 상세는 본문과 정답·근거를 빼고 풀기 상태만 반환
- 문서 삭제 엔드포인트 추가, 문제는 외래 키 CASCADE로 삭제
- 생성 중 삭제된 문서는 생성 작업이 조용히 끝남
- API·정책·흐름 문서 갱신
EOF
```

---

### Task 12: 화면 — 올리기·히스토리·문서·풀기

**Files:**
- 고침: `app/src/main/resources/static/index.html`(전체 새로 씀), `app/src/main/resources/static/auth.js`

**Interfaces:**
- Consumes:
  - `POST /api/study/sources`(JSON)
  - `POST /api/study/sources/files`(multipart `file`, `title`)
  - `GET /api/study/sources`, `GET /api/study/sources/{id}`, `DELETE /api/study/sources/{id}`
  - `POST /api/study/questions/{id}/answers`
- Produces: `auth.js`의 전역 `upload(path, formData)`, `del(path)`

- [ ] **Step 1: `auth.js`가 FormData와 DELETE를 보내게 한다**

`app/src/main/resources/static/auth.js`
- 첫 구조 분해:

```js
const { api, post, upload, del, login, logout } = (() => {
```

- `api` 안의 Content-Type 줄:

```js
    if (opt.body && !(opt.body instanceof FormData)) headers['Content-Type'] = 'application/json';
```

- 끝의 반환:

```js
  return {
    api,
    post: (path, body) => api(path, { method:'POST', body: JSON.stringify(body) }),
    // multipart는 브라우저가 boundary를 붙인 Content-Type을 직접 정한다.
    upload: (path, form) => api(path, { method:'POST', body: form }),
    del: path => api(path, { method:'DELETE' }),
    login, logout
  };
```

- [ ] **Step 2: `index.html`을 새로 쓴다**

`app/src/main/resources/static/index.html` 전체:

```html
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>PostForge 학습</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=IBM+Plex+Mono:wght@400;500;600&family=IBM+Plex+Sans+KR:wght@300;400;500;600;700&display=swap">
<style>
:root {
  --ground:#f3f6f6; --surface:#ffffff; --surface-2:#e9eeee;
  --ink:#10201f; --ink-2:#46585a; --ink-3:#7a8b8c;
  --rule:#d6dedf; --rule-soft:#e6ecec;
  --accent:#0d5c63; --accent-ink:#ffffff; --accent-soft:#dfeced;
  --warn:#a13a37;
  --sans:'IBM Plex Sans KR',-apple-system,'Apple SD Gothic Neo',system-ui,sans-serif;
  --mono:'IBM Plex Mono','IBM Plex Sans KR',ui-monospace,Menlo,monospace;
}
@media (prefers-color-scheme: dark) {
  :root {
    --ground:#0d1415; --surface:#131c1d; --surface-2:#1a2526;
    --ink:#e5eded; --ink-2:#a1b3b3; --ink-3:#6d8182;
    --rule:#253334; --rule-soft:#1c2829;
    --accent:#52b5bc; --accent-ink:#0d1415; --accent-soft:#15302f;
    --warn:#e08a84;
  }
}
*{box-sizing:border-box}
body{margin:0;background:var(--ground);color:var(--ink);font-family:var(--sans);font-size:15.5px;line-height:1.65;-webkit-font-smoothing:antialiased}
a{color:var(--accent);text-decoration:none}
button{font-family:var(--sans);cursor:pointer}
.wrap{max-width:46rem;margin:0 auto;padding:0 1.1rem 4rem}
header.site{border-bottom:2px solid var(--ink);padding:1.1rem 0 .9rem;margin-bottom:1rem;display:flex;align-items:center;gap:1rem;flex-wrap:wrap}
.brand{font-weight:700;font-size:1.25rem;letter-spacing:-.02em}
.brand small{font-family:var(--mono);font-size:.62rem;font-weight:500;letter-spacing:.16em;color:var(--accent);display:block;text-transform:uppercase}
.spacer{flex:1}
.authbox{display:flex;align-items:center;gap:.6rem;font-size:.85rem}
.authbox .me{color:var(--ink-2)}
.btn{display:inline-block;border:1px solid var(--rule);background:var(--surface);color:var(--ink);padding:.38rem .85rem;border-radius:3px;font-size:.85rem;line-height:1.4}
.btn:hover{border-color:var(--accent);color:var(--accent)}
.btn.primary{background:var(--accent);border-color:var(--accent);color:var(--accent-ink)}
.btn.primary:hover{opacity:.9;color:var(--accent-ink)}
.btn:disabled{opacity:.5;cursor:default}
.btn:focus-visible,.tabs button:focus-visible{outline:2px solid var(--accent);outline-offset:2px}
.panel{background:var(--surface);border:1px solid var(--rule);padding:1.2rem 1.3rem}
.tabs{display:flex;gap:1px;background:var(--rule);border:1px solid var(--rule);width:max-content;max-width:100%;margin-bottom:.8rem}
.tabs button{border:0;background:var(--surface);padding:.4rem 1.1rem;font-size:.86rem;color:var(--ink-2)}
.tabs button.on{background:var(--accent);color:var(--accent-ink);font-weight:600}
form.stack{display:flex;flex-direction:column;gap:.6rem}
textarea,input[type=text],input[type=password]{font-family:var(--sans);font-size:.9rem;border:1px solid var(--rule);background:var(--surface);color:var(--ink);border-radius:3px;padding:.55rem .7rem;width:100%}
textarea:focus,input:focus{outline:2px solid var(--accent);outline-offset:-1px}
textarea{resize:vertical;min-height:4.5rem}
input[type=file]{font-size:.85rem;max-width:100%}
.notice{font-size:.8rem;color:var(--ink-2);background:var(--surface-2);padding:.5rem .7rem;border-radius:3px;margin:0}
.muted{color:var(--ink-3);font-size:.8rem}
.row{display:flex;gap:.5rem;align-items:center;flex-wrap:wrap}
h2.sect{font-size:1rem;border-bottom:1px solid var(--ink);padding-bottom:.4rem;margin:1.6rem 0 .8rem}
.cards{display:flex;flex-direction:column;gap:1px;background:var(--rule-soft);border:1px solid var(--rule)}
.card{background:var(--surface);padding:.9rem 1.15rem;display:flex;flex-direction:column;gap:.35rem}
.card .title{color:var(--ink);font-weight:600;word-break:keep-all}
.card .date{font-family:var(--mono);font-size:.8rem;color:var(--ink-3);margin-right:.2rem}
.badge{font-family:var(--mono);font-size:.62rem;font-weight:600;letter-spacing:.06em;padding:.14em .5em;border-radius:2px;background:var(--surface-2);color:var(--ink-2)}
.badge.cat{background:var(--accent-soft);color:var(--accent)}
.empty{padding:2.4rem 1rem;text-align:center;color:var(--ink-3);background:var(--surface);border:1px solid var(--rule)}
h1.doc{font-size:1.35rem;font-weight:700;letter-spacing:-.02em;line-height:1.3;margin:.2rem 0 .4rem}
ul.notes{margin:.3rem 0 0;padding-left:1.2rem;font-size:.86rem;color:var(--ink-2)}
.q{font-size:1.1rem;font-weight:600;margin:.3rem 0 .8rem;letter-spacing:-.01em}
.result{font-weight:700;margin:.9rem 0 .2rem}
.result.ok{color:var(--accent)}
.result.no{color:var(--warn)}
.evidence{border-left:3px solid var(--accent);background:var(--accent-soft);padding:.55rem .8rem;white-space:pre-wrap;font-size:.88rem;margin:.4rem 0 .8rem}
.back{font-size:.82rem;display:inline-block;margin-bottom:.7rem}
.loading{padding:2.2rem;text-align:center;color:var(--ink-3);font-family:var(--mono);font-size:.8rem}
dialog{border:1px solid var(--rule);border-radius:4px;background:var(--surface);color:var(--ink);padding:1.5rem 1.6rem;max-width:22rem;width:90%}
dialog::backdrop{background:rgba(0,0,0,.45)}
dialog h3{margin:0 0 .8rem;font-size:1.05rem}
#toast{position:fixed;bottom:1.2rem;left:50%;transform:translateX(-50%);background:var(--ink);color:var(--ground);padding:.55rem 1.1rem;border-radius:4px;font-size:.85rem;opacity:0;transition:opacity .2s;pointer-events:none;max-width:90%}
#toast.show{opacity:1}
@media (prefers-reduced-motion: reduce){*{transition:none!important}}
</style>
</head>
<body>
<div class="wrap">
  <header class="site">
    <a href="#/" style="color:inherit"><div class="brand"><small>PostForge Study</small>내 자료로 공부하기</div></a>
    <div class="spacer"></div>
    <div class="authbox" id="authbox"></div>
  </header>
  <main id="app"><div class="loading">LOADING…</div></main>
</div>

<dialog id="loginDlg">
  <h3>로그인</h3>
  <form id="loginForm" class="stack">
    <input type="text" id="loginU" placeholder="아이디" autocomplete="username" required>
    <input type="password" id="loginP" placeholder="비밀번호" autocomplete="current-password" required>
    <button class="btn primary" type="submit">로그인</button>
    <button class="btn" type="button" onclick="loginDlg.close()">닫기</button>
  </form>
</dialog>
<div id="toast" role="status"></div>

<script src="/auth.js"></script>
<script>
'use strict';
const NOTICE = '개인 학습용이에요. 올린 문서와 문제는 나만 볼 수 있고, 다른 사람에게 공유되지 않아요.';
const $ = (s,el=document)=>el.querySelector(s);
const esc = s => String(s??'').replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const day = s => s ? `${+s.slice(5,7)}월 ${+s.slice(8,10)}일` : '';
let toastT;
function toast(msg){ const t=$('#toast'); t.textContent=msg; t.classList.add('show'); clearTimeout(toastT); toastT=setTimeout(()=>t.classList.remove('show'),2600); }

/* ---------- 인증 ---------- */
function renderAuth(){
  const el = $('#authbox');
  if (token()) {
    el.innerHTML = `<span class="me">${esc(meName()||'회원')}님</span><button class="btn" id="logoutBtn">로그아웃</button>`;
    $('#logoutBtn').onclick = () => logout();
  } else {
    el.innerHTML = `<button class="btn primary" id="loginBtn">로그인</button>`;
    $('#loginBtn').onclick = ()=>loginDlg.showModal();
  }
}
$('#loginForm').addEventListener('submit', async e=>{
  e.preventDefault();
  try {
    await login($('#loginU').value, $('#loginP').value);
    loginDlg.close(); toast('로그인되었습니다');
  } catch(err){ toast(err.message); }
});
// 로그인·로그아웃이나 만료로 인증이 바뀌면 다시 그린다(auth.js).
window.addEventListener('pf-auth', () => { renderAuth(); route(); });

/* ---------- 라우팅 ---------- */
let pollT;
function route(){
  clearTimeout(pollT);
  if (!token()) {
    $('#app').innerHTML = `<div class="empty">로그인하면 내가 올린 문서로 문제를 풀 수 있어요.<br><br>
      <button class="btn primary" onclick="loginDlg.showModal()">로그인</button></div>`;
    return;
  }
  const h = location.hash || '#/';
  let m;
  if ((m = h.match(/^#\/sources\/(\d+)\/solve$/))) return viewSolve(+m[1]);
  if ((m = h.match(/^#\/sources\/(\d+)$/))) return viewSource(+m[1]);
  return viewHome();
}
window.addEventListener('hashchange', route);

// 응답을 기다린 뒤에는 요청을 보낸 화면의 노드가 아직 붙어 있을 때만 그린다. 그사이 다른 화면으로 갔으면 그 화면을 덮지 않는다.
function loadingNode(){
  $('#app').innerHTML = '<div class="loading">LOADING…</div>';
  return $('#app').firstElementChild;
}

/* ---------- 홈: 올리기 · 히스토리 ---------- */
async function viewHome(){
  $('#app').innerHTML = `<section class="panel">
      <div class="tabs" role="tablist">
        <button type="button" class="on" data-tab="file">파일</button>
        <button type="button" data-tab="text">텍스트</button>
      </div>
      <form id="upForm" class="stack">
        <div data-pane="file">
          <input type="file" id="upFile" accept=".pdf,.hwp,.hwpx,.txt,.md">
          <p class="muted" style="margin:.4rem 0 0">PDF·HWP·HWPX·TXT·MD 파일을 20MB, 300쪽까지 올릴 수 있어요. PDF의 표는 줄글로 풀릴 수 있어요.</p>
        </div>
        <div data-pane="text" hidden>
          <textarea id="upText" rows="8" maxlength="600000" placeholder="공부할 내용을 붙여넣으세요."></textarea>
        </div>
        <input type="text" id="upTitle" maxlength="100" placeholder="제목 (파일은 비워 두면 파일 이름)">
        <p class="notice">${NOTICE}</p>
        <div class="row"><span class="spacer"></span><button class="btn primary" type="submit" id="upBtn">올리기</button></div>
      </form>
    </section>
    <h2 class="sect">히스토리</h2>
    <div id="hist" class="loading">LOADING…</div>`;
  let tab = 'file';
  document.querySelectorAll('.tabs button').forEach(b => b.onclick = () => {
    tab = b.dataset.tab;
    document.querySelectorAll('.tabs button').forEach(x => x.classList.toggle('on', x === b));
    document.querySelectorAll('[data-pane]').forEach(p => p.hidden = p.dataset.pane !== tab);
  });
  const form = $('#upForm'), btn = $('#upBtn');
  form.onsubmit = async e => {
    e.preventDefault();
    const title = $('#upTitle').value.trim();
    let request;
    if (tab === 'file') {
      const file = $('#upFile').files[0];
      if (!file) { toast('파일을 골라 주세요'); return; }
      const formData = new FormData();
      formData.append('file', file);
      if (title) formData.append('title', title);
      request = () => upload('/api/study/sources/files', formData);
    } else {
      const content = $('#upText').value;
      if (!content.trim() || !title) { toast('제목과 내용을 적어 주세요'); return; }
      request = () => post('/api/study/sources', { title, content });
    }
    btn.disabled = true; btn.textContent = '올리는 중…';
    try {
      const r = await request();
      if (form.isConnected) location.hash = `#/sources/${r.id}`;
    } catch(err){
      toast(err.message);
      if (btn.isConnected) { btn.disabled = false; btn.textContent = '올리기'; }
    }
  };
  const el = $('#hist');
  try {
    const list = await api('/api/study/sources');
    if (!el.isConnected) return;
    el.className = list.length ? 'cards' : 'empty';
    el.innerHTML = list.length ? list.map(histRow).join('') : '아직 올린 문서가 없어요.';
    el.querySelectorAll('[data-del]').forEach(b => b.onclick = () => removeSource(+b.dataset.del, b.dataset.title));
  } catch(e){ if (el.isConnected) el.textContent = e.message; }
}
function solveButton(s){
  if (s.questionStatus !== 'READY') return '<span class="badge cat">문제 만드는 중</span>';
  if (s.questionCount === 0) return '<span class="badge">문제 없음</span>';
  if (s.unsolvedCount === 0) return '<button class="btn" disabled>다 맞혔어요</button>';
  return `<a class="btn primary" href="#/sources/${s.id}/solve">${s.wrongCount > 0 ? '복습하기' : '풀기'}</a>`;
}
function histRow(s){
  const meta = s.questionStatus === 'READY' ? `문제 ${s.questionCount}개 · 틀린 문제 ${s.wrongCount}개` : '';
  return `<div class="card">
      <a class="title" href="#/sources/${s.id}"><span class="date">${day(s.createdAt)}</span> - ${esc(s.title)}</a>
      ${meta ? `<div class="muted">${meta}</div>` : ''}
      <div class="row">${solveButton(s)}<span class="spacer"></span><button class="btn" data-del="${s.id}" data-title="${esc(s.title)}">삭제</button></div>
    </div>`;
}
async function removeSource(id, title){
  if (!confirm(`'${title}' 문서와 그 문제를 지울까요? 되돌릴 수 없어요.`)) return;
  try { await del(`/api/study/sources/${id}`); toast('지웠어요'); }
  catch(e){ toast(e.message); }
  if (location.hash === `#/sources/${id}`) location.hash = '#/'; else route();
}

/* ---------- 문서 ---------- */
async function viewSource(id){
  const loading = loadingNode();
  let s;
  try { s = await api(`/api/study/sources/${id}`); } catch(e){ if (loading.isConnected) $('#app').innerHTML = `<div class="empty">${esc(e.message)}</div>`; return; }
  if (!loading.isConnected) return;
  $('#app').innerHTML = `<a class="back" href="#/">← 히스토리</a><section class="panel" id="doc"></section>`;
  renderSource(s);
  if (s.questionStatus === 'GENERATING') {
    const doc = $('#doc');
    const poll = async () => {
      if (!doc.isConnected) return;
      const next = await api(`/api/study/sources/${id}`).catch(() => null);
      if (!doc.isConnected) return;
      if (!next || next.questionStatus === 'GENERATING') { pollT = setTimeout(poll, 3000); return; }
      renderSource(next);
    };
    pollT = setTimeout(poll, 3000);
  }
}
function renderSource(s){
  const unsolved = s.questions.filter(q => !q.solved).length;
  const wrong = s.questions.filter(q => !q.solved && q.wrongCount > 0).length;
  const notes = s.extractionNotes.length
    ? `<div class="muted" style="margin-top:.6rem">변환하면서 놓친 것</div><ul class="notes">${s.extractionNotes.map(n => `<li>${esc(n)}</li>`).join('')}</ul>` : '';
  let body;
  if (s.questionStatus === 'GENERATING') {
    body = '<div class="loading">문제를 만드는 중이에요. 30초쯤 걸려요. 정답과 근거가 문서에 그대로 있는 문제만 남깁니다.</div>';
  } else if (!s.questions.length) {
    body = `<div class="empty">${esc(s.emptyReason || '문제가 없어요.')}</div>`;
  } else {
    body = `<p>문제 ${s.questions.length}개 · 못 맞힌 문제 ${unsolved}개 · 틀린 문제 ${wrong}개</p>`
      + (s.discardedQuestionCount ? `<p class="muted">AI가 낸 문제 중 ${s.discardedQuestionCount}개는 문서와 맞지 않아 뺐어요.</p>` : '')
      + `<div class="row">${unsolved
          ? `<a class="btn primary" href="#/sources/${s.id}/solve">${wrong ? '복습하기' : '풀기'}</a>`
          : '<button class="btn" disabled>다 맞혔어요</button>'}</div>`;
  }
  $('#doc').innerHTML = `<div class="muted">${day(s.createdAt)}</div><h1 class="doc">${esc(s.title)}</h1>${notes}
    <div style="margin-top:.8rem">${body}</div>
    <div class="row" style="margin-top:1rem"><span class="spacer"></span><button class="btn" id="delDoc">문서 삭제</button></div>`;
  $('#delDoc').onclick = () => removeSource(s.id, s.title);
}

/* ---------- 풀기 · 복습하기 ---------- */
async function viewSolve(id){
  const loading = loadingNode();
  let s;
  try { s = await api(`/api/study/sources/${id}`); } catch(e){ if (loading.isConnected) $('#app').innerHTML = `<div class="empty">${esc(e.message)}</div>`; return; }
  if (!loading.isConnected) return;
  const queue = s.questions.filter(q => !q.solved);
  let index = 0, right = 0;
  $('#app').innerHTML = `<a class="back" href="#/sources/${id}">← ${esc(s.title)}</a><section class="panel" id="solve"></section>`;
  const panel = $('#solve');
  if (!s.questions.length) { panel.innerHTML = `<p>${esc(s.emptyReason || '이 문서에는 문제가 없어요.')}</p>`; return; }
  if (!queue.length) { panel.innerHTML = '<p>이 문서의 문제를 다 맞혔어요.</p>'; return; }
  const show = () => {
    const q = queue[index];
    panel.innerHTML = `<div class="muted">${index + 1} / ${queue.length}${q.wrongCount ? ` · 전에 ${q.wrongCount}번 틀림` : ''}</div>
      <p class="q">${esc(q.question)}</p>
      <form id="ansForm" class="stack">
        <input type="text" id="ans" maxlength="200" autocomplete="off" placeholder="문서에 나온 용어로 답해 보세요">
        <div class="row"><button class="btn primary" type="submit">확인</button><button class="btn" type="button" id="skip">모르겠어요</button></div>
      </form>
      <div id="after"></div>`;
    const input = $('#ans');
    input.focus();
    const submit = async value => {
      panel.querySelectorAll('#ansForm button').forEach(b => b.disabled = true);
      input.readOnly = true;
      let r;
      try { r = await post(`/api/study/questions/${q.id}/answers`, { answer: value }); }
      catch(e){
        if (!panel.isConnected) return;
        toast(e.message);
        panel.querySelectorAll('#ansForm button').forEach(b => b.disabled = false);
        input.readOnly = false;
        return;
      }
      if (!panel.isConnected) return;
      if (r.correct) right++;
      $('#after').innerHTML = `<p class="result ${r.correct ? 'ok' : 'no'}">${r.correct ? '맞았어요' : '틀렸어요'}</p>
        <div class="muted">정답 · ${esc(r.answer)}</div><div class="evidence">${esc(r.evidence)}</div>
        <button class="btn primary" id="next">${index + 1 < queue.length ? '다음' : '결과 보기'}</button>`;
      $('#next').focus();
      $('#next').onclick = () => { index++; index < queue.length ? show() : finish(); };
    };
    $('#ansForm').onsubmit = e => { e.preventDefault(); submit(input.value); };
    $('#skip').onclick = () => submit('');
  };
  const finish = () => {
    const missed = queue.length - right;
    panel.innerHTML = `<p class="q">${queue.length}개 중 ${right}개를 맞혔어요.</p>`
      + (missed ? '<p>틀린 문제는 히스토리의 복습하기로 다시 풀 수 있어요.</p>' : '<p>이번에 모두 맞혔어요.</p>')
      + '<a class="btn primary" href="#/">히스토리로</a>';
  };
  show();
}

renderAuth();
route();
</script>
</body>
</html>
```

- [ ] **Step 3: 화면 코드를 문법 검사한다**

```bash
node -e "const fs=require('fs');const h=fs.readFileSync('app/src/main/resources/static/index.html','utf8');const m=[...h.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(x=>x[1]).join('\n');new Function(m);console.log('index.html script OK')" && node --check app/src/main/resources/static/auth.js && echo 'auth.js OK'
```

Expected: `index.html script OK`와 `auth.js OK`

- [ ] **Step 4: 로컬에서 띄워 넓은 폭과 400px 화면을 찍어 본다**

Docker의 `postforge-db`·`postforge-redis`와 로컬 Ollama(`localhost:11434`, `qwen3:8b`)가 떠 있어야 한다. 학습 DB는 1단계에서 끈 8081 인스턴스가 쓰던 `postforge_study`를 쓴다. Flyway가 V0001~V0005를 적용한다.

```bash
./gradlew :app:bootJar -PexcludeTags=integration
docker exec -i postforge-db sh -c 'psql -X -U "$POSTGRES_USER" -d postforge_study' < scripts/local-demo-seed.sql
java -jar app/build/libs/app.jar \
  --spring.config.import='optional:file:/Users/rat/IdeaProjects/post-forge/.env.local[.properties]' \
  --POSTGRES_DB=postforge_study --server.port=8081 --spring.data.redis.database=1 > /tmp/postforge-8081.log 2>&1 &
until curl -sf localhost:8081/actuator/health >/dev/null; do sleep 2; done; echo up
```

Expected: `up`. 데모 시드는 `accounts`·`account_roles`에만 넣는다. 두 표는 V0000부터 있으므로 앱을 띄우기 전에 넣어도 된다.

스크린숏 스크립트는 스크래치 디렉터리에 둔다. 레포에는 넣지 않는다.

```bash
SHOT=$(mktemp -d) && cd "$SHOT" && npm init -y >/dev/null && npm i playwright-core@1.55.0 >/dev/null
cat > shot.mjs <<'EOF'
import { chromium } from 'playwright-core';
const exe = '/Users/rat/Library/Caches/ms-playwright/chromium-1223/chrome-mac-arm64/Google Chrome for Testing.app/Contents/MacOS/Google Chrome for Testing';
const base = 'http://localhost:8081';
const browser = await chromium.launch({ executablePath: exe });
for (const [name, width] of [['wide', 1280], ['narrow', 400]]) {
  const page = await browser.newPage({ viewport: { width, height: 900 } });
  await page.goto(base + '/');
  await page.evaluate(() => login('demouser', 'Demo1234'));
  const id = await page.evaluate(async () => (await post('/api/study/sources', { title: '격리 수준 정리',
    content: 'READ COMMITTED는 커밋된 데이터만 읽는다.\nREPEATABLE READ는 트랜잭션 시작 시점의 MVCC 스냅샷으로 읽는다.\n범위 조건으로 다시 읽으면 팬텀 리드가 생길 수 있다.\n' })).id);
  await page.goto(`${base}/#/sources/${id}`);
  await page.waitForFunction(() => !document.body.innerText.includes('문제를 만드는 중'), null, { timeout: 120000 });
  await page.screenshot({ path: `${name}-doc.png`, fullPage: true });
  await page.goto(base + '/#/');
  await page.waitForSelector('#hist.cards, #hist.empty');
  await page.screenshot({ path: `${name}-home.png`, fullPage: true });
  await page.goto(`${base}/#/sources/${id}/solve`);
  await page.waitForTimeout(800);
  await page.screenshot({ path: `${name}-solve.png`, fullPage: true });
  await page.close();
}
await browser.close();
console.log(process.cwd());
EOF
node shot.mjs
```

Expected: 디렉터리 경로가 찍힌다. 그 안의 `wide-*.png`와 `narrow-*.png`를 Read 도구로 열어 본다. 확인할 것은 이렇다.
- 400px에서 가로 스크롤이 생기지 않는다.
- 버튼과 제목이 넘치지 않는다.
- 고지 문구가 보인다.
- 히스토리 행이 "날짜 - 제목 · 틀린 문제 N개 · 버튼" 순서로 나온다.

Ollama가 꺼져 있으면 문서 화면에 "AI가 응답하지 않았어요"가 나온다. 이 경우 풀기 화면은 비어 있는 것이 맞다. 결과를 보고할 때 그렇게 적는다.

확인이 끝나면 8081 앱을 끈다.

```bash
kill %1 2>/dev/null || pkill -f 'server.port=8081'
```

- [ ] **Step 5: 커밋한다**

```bash
git add app/src/main/resources/static/index.html app/src/main/resources/static/auth.js
git commit -F - <<'EOF'
feat(study): 올리기·히스토리·풀기 화면 추가

- 파일·텍스트 올리기 탭과 개인 학습용 고지
- 히스토리에 날짜 - 제목, 틀린 문제 수, 풀기·복습하기·삭제 버튼
- 문서 화면에 변환하며 놓친 것과 0개일 때 이유 표시
- 풀기 화면은 못 맞힌 문제를 차례로 내고 정답·근거를 보여 줌
- auth.js가 FormData 업로드와 DELETE를 보내게 함
EOF
```
