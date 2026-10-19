# 학습 플랫폼 단순 흐름 1단계: 지우기 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 단순 흐름에 없는 학습 기능과 게시판을 지운다. 끝나면 "텍스트를 올리면 근거가 검증된 문제가 생긴다"만 남는다.

**Architecture:**
- study 모듈에서 아래 코드와 열을 지운다(V0001): 빈 페이지 정리, 가르치기, 꼬리질문, 직접 만든 문제, 기록·잔디·게이트 지표, 규칙 문제, 간격 반복.
- board 모듈을 지운다. 그 모듈만 쓰던 core 포트·`PageResponse`, auth 어댑터, app의 보안·OpenAPI·스케줄링 설정도 함께 지운다(V0002).
- 문제 생성 흐름은 그대로 둔다: 커밋 뒤 비동기 생성, 기동 직후 복구, `@Version`과 상태 검사로 이중 저장 방지.

**Tech Stack:** Java 21, Spring Boot 3.5.14, Spring Data JPA, Flyway, PostgreSQL 18(Testcontainers), JUnit 5, AssertJ, ArchUnit, 정적 HTML/JS

**Spec:** `docs/superpowers/specs/2026-10-19-study-simple-flow-design.md`

## Global Constraints

- 작업 브랜치는 `release/postforge-study`다. push하지 않는다.
- 커밋 메시지 형식:
  - 첫 줄은 한국어로 `type(scope): 요약`이다.
  - 빈 줄 하나를 두고 `- ` 목록을 쓴다. 한 줄에 변경점 하나다.
  - `Co-Authored-By` 줄은 넣지 않는다.
- 동작을 바꾸면 그 동작을 설명하는 문서를 같은 커밋에서 고친다.
- 삭제 이유는 ADR-009에만 남긴다. 코드를 보존하려는 주석이나 비활성 코드는 남기지 않는다.
- V0000은 고치지 않는다.
  - 스키마 변경은 `app/src/main/resources/db/migration/VNNNN__*.sql`에 쌓는다.
  - 파일 머리에 Owner·Purpose·Tables·Compatibility·Rollback·Verification 헤더를 단다.
  - 표 이름 앞에는 `public.`을 붙인다. V0000이 search_path를 비우기 때문이다.
- 모든 프로필이 `ddl-auto=validate`다. 그래서 커밋마다 엔티티와 표가 맞아야 한다.
- 테스트는 Testcontainers로 PostgreSQL을 띄운다. Docker가 켜져 있어야 한다.
- `git stash`와 `git stash pop`을 쓰지 않는다.
- 운영 설정(docker-compose.prod.yml, application-prod.yml, .env)은 레포 밖에 있다. 건드리지 않는다.
- 마이그레이션 번호는 이렇게 나눈다. spec은 1단계를 V0001 하나로 적었지만 둘로 나눈다.
  - 이 단계: V0001(학습), V0002(게시판)
  - 2단계: V0003
  - 3단계: V0004
  - 4단계: V0005

## File Structure

Task 1(학습 정리)
- 지움:
  - `study/src/main/java/dev/iamrat/study/domain/`: `GapFinder`, `RecallGrade`, `StudyStreak`, `StudyRecord`, `StudyRecordRepository`, `TodayPlan`, `KeyPointExtractor`, `ReviewScheduler`, `ReviewGrade`
  - `study/src/main/java/dev/iamrat/study/application/`: `StudyAiService`, `StudyStatsService`, `RuleQuestionGenerator`, `StudyPracticeService`
  - `study/src/test/java/dev/iamrat/study/domain/`: `GapFinderTest`, `RecallGradeTest`, `StudyStreakTest`, `TodayPlanTest`, `KeyPointExtractorTest`, `ReviewSchedulerTest`
  - `study/src/test/java/dev/iamrat/study/application/RuleQuestionGeneratorTest.java`
  - `ai/src/main/resources/prompts/study-student-system.md`, `study-follow-up-system.md`
- 고침: study의 `StudySource`, `StudyQuestion`, `StudySourceRepository`, `StudyQuestionRepository`, `StudySourceService`, `StudyController`, `StudyErrorCode`, `StudyFlowTest`, `FakeStudyAssistant`
- 고침: `core/.../study/StudyAssistant.java`
- 고침: ai의 `StudyAssistantService`, `PromptResourceLoader`, 각 테스트
- 고침: `app/src/test/java/dev/iamrat/app/ReadEndpointSmokeTest.java`, `app/src/main/resources/static/study.html`
- 만듦: `app/src/main/resources/db/migration/V0001__study_remove_unused_features.sql`, `docs/decisions/adr-009-simplify-learning-flow.md`
- 문서: `README.md`, `CLAUDE.md`, `docs/README.md`, `docs/policy.md`, `docs/architecture/flows.md`, `docs/architecture/module-dependencies.md`, `docs/database/schema-ownership.md`, `docs/api/README.md`, `docs/decisions/adr-008-switch-to-learning-platform.md`

Task 2(게시판 제거)
- 지움:
  - `board/` 전체
  - `core/src/main/java/dev/iamrat/core/account/`: `AccountProfile`, `AccountProfileDetails`, `AccountProfileManager`, `AccountProfileReader`
  - `core/src/main/java/dev/iamrat/core/global/dto/PageResponse.java`, `core/src/test/java/dev/iamrat/core/global/dto/PageResponseTest.java`
  - `auth/src/main/java/dev/iamrat/auth/account/application/`: `AccountProfileManagerAdapter`, `AccountProfileReaderAdapter`
  - 위 두 어댑터의 테스트
  - `app/src/main/java/dev/iamrat/app/config/scheduling/SchedulingConfig.java`
  - `app/src/main/resources/static/index.html`(게시판 화면)
- 옮김: `app/src/main/resources/static/study.html`을 `app/src/main/resources/static/index.html`로
- 고침:
  - 빌드: `settings.gradle`, `app/build.gradle`, `core/build.gradle`
  - app 설정: `PostForgeAuthorizationRules`, `PostForgeOpenApiRoutes`, `PostForgeOpenApiGroups`
  - app 테스트: `SecurityConfigRegressionTest`, `CorsConfigTest`, `ReadEndpointSmokeTest`, `ModuleBoundaryTest`
  - 그 밖: `auth.js`, `application.yml`(주석 한 줄), `scripts/local-demo-seed.sql`, `study/src/test/resources/db/testdata/afterMigrate.sql`
- 만듦: `app/src/main/resources/db/migration/V0002__remove_board_tables.sql`
- 문서: `README.md`, `CLAUDE.md`, `docs/policy.md`, `docs/architecture/flows.md`, `docs/architecture/module-dependencies.md`, `docs/architecture/redis-cache-strategy.md`, `docs/database/schema-ownership.md`, `docs/database/postforge-mvp-erd.md`, `docs/api/README.md`, `docs/performance/README.md`

---

### Task 1: 단순 흐름에 없는 학습 기능 지우기 (V0001)

**Files:** 위 File Structure의 Task 1 목록

**Interfaces:**
- Consumes: 없음(첫 작업)
- Produces (뒤 단계가 쓰는 이름):
  - `StudySource.create(Long ownerAccountId, String title, String content, LocalDateTime now)`
  - `StudySource.questionsReady(int drafted, int discarded)`
  - `StudyQuestion.create(StudySource source, String question, String evidence, LocalDateTime now)`
  - `StudySourceService(StudySourceRepository, StudyQuestionRepository, StudyAssistant, TransactionTemplate, Executor, Clock)`
  - `StudySourceService` 메서드: `create`, `list`, `get`, `resumeGenerating`
  - `StudySourceService.SourceDetail(id, title, content, questionStatus, draftedQuestionCount, discardedQuestionCount, questions, emptyReason, createdAt)`
  - `StudySourceService.QuestionView(id, question, evidence)`
  - `StudyAssistant.draftQuestions(String content, int limit)` 하나만 남는다.
  - `StudyErrorCode`: `SOURCE_NOT_FOUND`, `EVIDENCE_NOT_IN_SOURCE`
  - `FakeStudyAssistant.drafts` 필드

- [ ] **Step 1: 옛 학습 앱(8081)을 끈다**

10/2부터 옛 jar로 떠 있는 도그푸딩 인스턴스다. 사용자가 끄기로 했다(spec "지우는 것").

```bash
ps -o pid=,command= -p 1646
```

Expected: `java -jar app.jar ... --POSTGRES_DB=postforge_study --server.port=8081 ...`가 보인다. 다른 프로세스가 보이면 끄지 말고 멈춘다.

```bash
kill 1646 && sleep 3 && (lsof -nP -iTCP:8081 -sTCP:LISTEN || echo "8081 free")
```

Expected: `8081 free`

- [ ] **Step 2: 남길 동작을 고정하는 테스트로 `StudyFlowTest`를 바꾼다**

`study/src/test/java/dev/iamrat/study/application/StudyFlowTest.java` 전체를 아래로 바꾼다. 규칙 문제 대체가 사라지므로 "LLM이 아무것도 안 내면 0개와 이유"가 새 기대다. 너무 긴 초안도 버린 수에 넣는다.

```java
package dev.iamrat.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.study.application.StudySourceService.QuestionView;
import dev.iamrat.study.application.StudySourceService.SourceDetail;
import dev.iamrat.study.domain.StudyQuestionRepository;
import dev.iamrat.study.domain.StudySource;
import dev.iamrat.study.domain.StudySourceRepository;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
@Import(StudyFlowTest.Config.class)
class StudyFlowTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 1, 9, 0);
    private static final AtomicLong ACCOUNTS = new AtomicLong();
    private static final String CONTENT = """
        # 트랜잭션 격리 수준
        - 커밋된 데이터만 읽는다
        - 문장마다 새 스냅샷을 쓴다
        - 팬텀 리드가 생길 수 있다
        """;

    @TestConfiguration
    static class Config {
        @Bean
        MutableClock clock() {
            return new MutableClock(NOW.atZone(SEOUL).toInstant(), SEOUL);
        }

        @Bean
        FakeStudyAssistant studyAssistant() {
            return new FakeStudyAssistant();
        }

        @Bean
        Executor applicationTaskExecutor() {
            return Runnable::run;
        }
    }

    @Autowired private StudySourceService sources;
    @Autowired private FakeStudyAssistant assistant;
    @Autowired private MutableClock clock;
    @Autowired private StudySourceRepository sourceRepository;
    @Autowired private StudyQuestionRepository questionRepository;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private ConfigurableApplicationContext context;

    private long me;

    @BeforeEach
    void setUp() {
        me = ACCOUNTS.incrementAndGet();
        clock.set(NOW.atZone(SEOUL).toInstant());
        assistant.drafts = List.of();
    }

    @Test
    @DisplayName("LLM 질문 중 근거가 자료에 없는 것은 버리고 남은 질문만 저장한다")
    void keepsOnlyQuestionsWithVerbatimEvidence() {
        assistant.drafts = List.of(
            new QuestionDraft("READ COMMITTED는 어떤 데이터를 읽나요?", "커밋된 데이터만 읽는다"),
            new QuestionDraft("팬텀 리드는 왜 생기나요?", "범위 잠금이 없어서 팬텀 리드가 생긴다")
        );

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.questionStatus()).isEqualTo("READY");
        assertThat(detail.discardedQuestionCount()).isEqualTo(1);
        assertThat(detail.questions()).extracting(QuestionView::question)
            .containsExactly("READ COMMITTED는 어떤 데이터를 읽나요?");
    }

    @Test
    @DisplayName("LLM이 초안을 하나도 내지 않으면 문제 없이 끝내고, 응답이 없었다고 알려 준다")
    void llmSilenceLeavesNoQuestionsAndSaysSo() {
        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.questionStatus()).isEqualTo("READY");
        assertThat(detail.questions()).isEmpty();
        assertThat(detail.emptyReason()).isEqualTo("AI가 응답하지 않았어요. 잠시 뒤 다시 올려 주세요.");
    }

    @Test
    @DisplayName("근거는 자료에 있어도 문제가 너무 길어 쓸 수 없는 초안은 버린 수에 넣는다")
    void tooLongQuestionCountsAsDiscarded() {
        assistant.drafts = List.of(new QuestionDraft("가".repeat(501), "커밋된 데이터만 읽는다"));

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.draftedQuestionCount()).isEqualTo(1);
        assertThat(detail.discardedQuestionCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("LLM 초안을 모두 버려서 0개가 되면 이유에 버린 수가 나온다")
    void emptyReasonMentionsDiscardedDrafts() {
        assistant.drafts = List.of(
            new QuestionDraft("지어낸 문제", "자료에 없는 문장입니다"),
            new QuestionDraft("또 지어낸 문제", "이것도 자료에 없는 문장")
        );

        Long sourceId = sources.create(me, "메모", "짧은 메모");

        assertThat(sources.get(me, sourceId).emptyReason()).isEqualTo("AI가 낸 문제 2개가 문서와 맞지 않아 모두 뺐어요.");
    }

    @Test
    @DisplayName("문제가 하나라도 있으면 0개 사유는 비어 있다")
    void noEmptyReasonWhenQuestionsExist() {
        assistant.drafts = List.of(new QuestionDraft("무엇을 읽나요?", "커밋된 데이터만 읽는다"));

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        assertThat(sources.get(me, sourceId).emptyReason()).isNull();
    }

    @Test
    @DisplayName("남의 자료는 없는 것처럼 다룬다")
    void hidesOtherAccountsData() {
        Long sourceId = sources.create(me, "격리 수준", CONTENT);
        long other = ACCOUNTS.incrementAndGet();

        assertThat(sources.list(other)).isEmpty();
        assertThatThrownBy(() -> sources.get(other, sourceId))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.SOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("자료마다 LLM이 낸 초안 수와 버린 수를 남긴다")
    void sourceKeepsDraftedAndDiscardedCounts() {
        assistant.drafts = List.of(
            new QuestionDraft("무엇을 읽나요?", "커밋된 데이터만 읽는다"),
            new QuestionDraft("스냅샷은요?", "문장마다 새 스냅샷을 쓴다"),
            new QuestionDraft("지어낸 문제", "자료에 없는 문장입니다")
        );

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.draftedQuestionCount()).isEqualTo(3);
        assertThat(detail.discardedQuestionCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("재시작으로 생성이 끊겨 GENERATING에 머문 자료는 기동 직후 다시 생성한다")
    void resumesStuckGenerationWhenApplicationIsReady() {
        assistant.drafts = List.of(new QuestionDraft("무엇을 읽나요?", "커밋된 데이터만 읽는다"));
        Long sourceId = sourceRepository.save(StudySource.create(me, "끊긴 자료", CONTENT, NOW)).getId();
        assertThat(sources.get(me, sourceId).questionStatus()).isEqualTo("GENERATING");

        context.publishEvent(new ApplicationReadyEvent(new SpringApplication(), new String[0], context, Duration.ZERO));

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.questionStatus()).isEqualTo("READY");
        assertThat(detail.questions()).extracting(QuestionView::question).containsExactly("무엇을 읽나요?");
    }

    @Test
    @DisplayName("같은 자료의 생성이 두 번 맡겨져 차례로 돌아도(원래 작업과 기동 직후 복구) 문제는 한 번만 저장된다")
    void duplicateGenerationJobsSaveQuestionsOnce() {
        assistant.drafts = List.of(new QuestionDraft("무엇을 읽나요?", "커밋된 데이터만 읽는다"));
        List<Runnable> queued = new ArrayList<>();
        StudySourceService queuedSources = new StudySourceService(
            sourceRepository, questionRepository, assistant, transactionTemplate, queued::add, clock);
        Long sourceId = queuedSources.create(me, "격리 수준", CONTENT);
        queuedSources.resumeGenerating();

        queued.forEach(Runnable::run);

        assertThat(sources.get(me, sourceId).questions()).extracting(QuestionView::question)
            .containsExactly("무엇을 읽나요?");
    }
}
```

`study/src/test/java/dev/iamrat/study/application/FakeStudyAssistant.java` 전체:

```java
package dev.iamrat.study.application;

import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import java.util.List;

/** LLM 대신 테스트가 정한 답을 돌려준다. 빈 목록은 LLM 장애와 같다. */
class FakeStudyAssistant implements StudyAssistant {

    List<QuestionDraft> drafts = List.of();

    @Override
    public List<QuestionDraft> draftQuestions(String content, int limit) {
        return drafts;
    }
}
```

- [ ] **Step 3: 테스트가 컴파일조차 안 되는 것을 확인한다**

Run: `./gradlew :study:compileTestJava`
Expected: FAIL. `StudySourceService` 생성자 인자 수가 맞지 않고, `StudyAssistant`의 `askAsStudent`·`draftFollowUps`가 구현되지 않았다는 오류가 난다.

- [ ] **Step 4: 지울 파일을 지운다**

```bash
git rm study/src/main/java/dev/iamrat/study/domain/{GapFinder,RecallGrade,StudyStreak,StudyRecord,StudyRecordRepository,TodayPlan,KeyPointExtractor,ReviewScheduler,ReviewGrade}.java \
  study/src/main/java/dev/iamrat/study/application/{StudyAiService,StudyStatsService,RuleQuestionGenerator,StudyPracticeService}.java \
  study/src/test/java/dev/iamrat/study/domain/{GapFinderTest,RecallGradeTest,StudyStreakTest,TodayPlanTest,KeyPointExtractorTest,ReviewSchedulerTest}.java \
  study/src/test/java/dev/iamrat/study/application/RuleQuestionGeneratorTest.java \
  ai/src/main/resources/prompts/study-student-system.md ai/src/main/resources/prompts/study-follow-up-system.md
```

- [ ] **Step 5: core 계약을 줄인다**

`core/src/main/java/dev/iamrat/core/study/StudyAssistant.java` 전체:

```java
package dev.iamrat.core.study;

import java.util.List;

/**
 * 학습 문제 초안을 만드는 LLM. 묻기만 하고 채점하지 않는다.
 * 실패하면 빈 목록을 돌려주고, 근거 검증은 호출하는 쪽이 맡는다.
 */
public interface StudyAssistant {

    List<QuestionDraft> draftQuestions(String content, int limit);
}
```

- [ ] **Step 6: ai 모듈에서 학생 질문·꼬리질문을 지운다**

`ai/src/main/java/dev/iamrat/ai/study/application/StudyAssistantService.java` 전체:

```java
package dev.iamrat.ai.study.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.ai.support.application.TextGenerationClient;
import dev.iamrat.ai.support.prompt.PromptResourceLoader;
import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 학습 자료로 질문 초안을 만든다.
 * 근거 검증은 하지 않는다. 그 판단은 study 모듈이 결정적으로 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyAssistantService implements StudyAssistant {

    private static final String QUESTION_PROMPT_PATH = "prompts/study-question-system.md";
    private static final ObjectMapper JSON = new ObjectMapper();
    // ponytail: 자료 앞부분만 보낸다. 로컬 8B 모델의 문맥과 응답 시간 안에 두려는 상한이며,
    // 긴 자료 전체에서 문제를 내려면 문단 묶음 단위로 나눠 여러 번 요청한다.
    private static final int CONTENT_LIMIT = 4_000;

    private final TextGenerationClient textGenerationClient;
    private final PromptResourceLoader promptResourceLoader;

    @Override
    public List<QuestionDraft> draftQuestions(String content, int limit) {
        String response = textGenerationClient.generate(
            promptResourceLoader.render(QUESTION_PROMPT_PATH, Map.of("limit", String.valueOf(limit))),
            "[자료]\n" + clip(content)
        );
        return parseArray(response, node -> new QuestionDraft(text(node, "question"), text(node, "evidence")));
    }

    private static String clip(String content) {
        return content.length() <= CONTENT_LIMIT ? content : content.substring(0, CONTENT_LIMIT);
    }

    /** 모델이 코드 블록이나 군말을 붙여도 처음 '['부터 마지막 ']'까지를 JSON 배열로 읽는다. */
    private static <T> List<T> parseArray(String response, Function<JsonNode, T> mapper) {
        if (response == null) {
            return List.of();
        }
        int start = response.indexOf('[');
        int end = response.lastIndexOf(']');
        if (start < 0 || end <= start) {
            return List.of();
        }
        try {
            JsonNode array = JSON.readTree(response.substring(start, end + 1));
            List<T> items = new ArrayList<>();
            for (JsonNode node : array) {
                T item = mapper.apply(node);
                if (item != null) {
                    items.add(item);
                }
            }
            return items;
        } catch (JsonProcessingException e) {
            log.warn("study assistant output is not a JSON array. reason={}", e.getOriginalMessage());
            return List.of();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || !value.isTextual() ? null : value.asText();
    }
}
```

`ai/src/main/java/dev/iamrat/ai/support/prompt/PromptResourceLoader.java`의 목록을 하나로 줄인다.

```java
    private static final List<String> PROMPT_RESOURCE_PATHS = List.of(
        "prompts/study-question-system.md"
    );
```

`ai/src/test/java/dev/iamrat/ai/support/prompt/PromptResourceLoaderTest.java`의 `load_readsStudyPromptResources`를 아래로 바꾼다.

```java
    @Test
    @DisplayName("학습 프롬프트 리소스를 읽을 수 있다")
    void load_readsStudyPromptResources() {
        assertThat(loader.load("prompts/study-question-system.md")).contains("복습 문제를 만드는 출제자");
    }
```

`ai/src/test/java/dev/iamrat/ai/study/application/StudyAssistantServiceTest.java`:
- `extractsStudentQuestions`와 `draftsFollowUpsFromContextAndParentQuestion` 테스트 메서드를 지운다.
- `returnsEmptyOnMissingOrBrokenOutput`는 아래로 바꾼다.

```java
    @Test
    @DisplayName("모델 응답이 없거나 JSON이 아니면 빈 목록을 돌려준다")
    void returnsEmptyOnMissingOrBrokenOutput() {
        model.response = null;
        assertThat(assistant.draftQuestions("자료", 3)).isEmpty();

        model.response = "[{\"question\": \"끊긴 응답";
        assertThat(assistant.draftQuestions("자료", 3)).isEmpty();
    }
```

- [ ] **Step 7: study 도메인을 줄인다**

`study/src/main/java/dev/iamrat/study/domain/StudySource.java` 전체:

```java
package dev.iamrat.study.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "study_sources")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudySource {

    public enum QuestionStatus { GENERATING, READY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ownerAccountId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 20000)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionStatus questionStatus;

    // LLM이 낸 문제 초안 수. 0이면 LLM이 응답하지 않은 것이다.
    @Column(nullable = false)
    private int draftedQuestionCount;

    // 쓸 수 없어 버린 초안 수.
    @Column(nullable = false)
    private int discardedQuestionCount;

    // 원래 생성 작업과 기동 직후 복구가 같은 자료를 함께 맡아도 한쪽 저장만 남게 한다.
    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static StudySource create(Long ownerAccountId, String title, String content, LocalDateTime now) {
        StudySource source = new StudySource();
        source.ownerAccountId = ownerAccountId;
        source.title = title;
        source.content = content;
        source.questionStatus = QuestionStatus.GENERATING;
        source.createdAt = now;
        return source;
    }

    public void questionsReady(int draftedQuestionCount, int discardedQuestionCount) {
        this.questionStatus = QuestionStatus.READY;
        this.draftedQuestionCount = draftedQuestionCount;
        this.discardedQuestionCount = discardedQuestionCount;
    }
}
```

`study/src/main/java/dev/iamrat/study/domain/StudyQuestion.java` 전체:

```java
package dev.iamrat.study.domain;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "study_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sourceId;

    @Column(nullable = false)
    private Long ownerAccountId;

    @Column(nullable = false, length = 500)
    private String question;

    @Column(nullable = false, length = 1000)
    private String evidence;

    // 같은 행을 동시에 고치면 늦게 커밋하는 쪽이 실패한다.
    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** 근거가 자료에 그대로 있어야 만들어진다. */
    public static StudyQuestion create(StudySource source, String question, String evidence, LocalDateTime now) {
        if (!EvidenceVerifier.isQuoted(source.getContent(), evidence)) {
            throw new CustomException(StudyErrorCode.EVIDENCE_NOT_IN_SOURCE);
        }
        StudyQuestion created = new StudyQuestion();
        created.sourceId = source.getId();
        created.ownerAccountId = source.getOwnerAccountId();
        created.question = question;
        created.evidence = evidence;
        created.createdAt = now;
        return created;
    }
}
```

`study/src/main/java/dev/iamrat/study/domain/StudySourceRepository.java` 전체:

```java
package dev.iamrat.study.domain;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudySourceRepository extends JpaRepository<StudySource, Long> {

    Optional<StudySource> findByIdAndOwnerAccountId(Long id, Long ownerAccountId);

    List<StudySource> findByOwnerAccountIdOrderByIdDesc(Long ownerAccountId);

    List<StudySource> findByQuestionStatus(StudySource.QuestionStatus questionStatus);

    /** 남의 자료는 403이 아니라 404로 숨긴다. 있는지조차 알리지 않는다. */
    default StudySource getOwned(Long id, Long ownerAccountId) {
        return findByIdAndOwnerAccountId(id, ownerAccountId)
            .orElseThrow(() -> new CustomException(StudyErrorCode.SOURCE_NOT_FOUND));
    }
}
```

`study/src/main/java/dev/iamrat/study/domain/StudyQuestionRepository.java` 전체:

```java
package dev.iamrat.study.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyQuestionRepository extends JpaRepository<StudyQuestion, Long> {

    List<StudyQuestion> findBySourceIdOrderById(Long sourceId);
}
```

`study/src/main/java/dev/iamrat/study/support/error/StudyErrorCode.java` 전체:

```java
package dev.iamrat.study.support.error;

import dev.iamrat.core.global.error.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum StudyErrorCode implements ErrorCode {

    SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "학습 자료를 찾을 수 없습니다"),
    EVIDENCE_NOT_IN_SOURCE(HttpStatus.BAD_REQUEST, "근거는 자료에 있는 문장을 그대로 옮겨야 합니다");

    private final HttpStatus httpStatus;
    private final String message;
}
```

- [ ] **Step 8: 서비스와 컨트롤러를 줄인다**

`study/src/main/java/dev/iamrat/study/application/StudySourceService.java` 전체:

```java
package dev.iamrat.study.application;

import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import dev.iamrat.study.domain.EvidenceVerifier;
import dev.iamrat.study.domain.StudyQuestion;
import dev.iamrat.study.domain.StudyQuestionRepository;
import dev.iamrat.study.domain.StudySource;
import dev.iamrat.study.domain.StudySourceRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
public class StudySourceService {

    private static final int QUESTION_LIMIT = 8;

    public record SourceSummary(Long id, String title, String questionStatus, LocalDateTime createdAt) {
    }

    public record SourceDetail(
        Long id,
        String title,
        String content,
        String questionStatus,
        int draftedQuestionCount,
        int discardedQuestionCount,
        List<QuestionView> questions,
        String emptyReason,
        LocalDateTime createdAt
    ) {
    }

    public record QuestionView(Long id, String question, String evidence) {
    }

    private final StudySourceRepository sourceRepository;
    private final StudyQuestionRepository questionRepository;
    private final StudyAssistant studyAssistant;
    private final TransactionTemplate transactionTemplate;
    private final Executor executor;
    private final Clock clock;

    public StudySourceService(
        StudySourceRepository sourceRepository,
        StudyQuestionRepository questionRepository,
        StudyAssistant studyAssistant,
        TransactionTemplate transactionTemplate,
        @Qualifier("applicationTaskExecutor") Executor executor,
        Clock clock
    ) {
        this.sourceRepository = sourceRepository;
        this.questionRepository = questionRepository;
        this.studyAssistant = studyAssistant;
        this.transactionTemplate = transactionTemplate;
        this.executor = executor;
        this.clock = clock;
    }

    /**
     * 자료 저장은 바로 커밋하고, 느린 LLM 질문 생성은 뒤로 넘긴다.
     * 이 메서드에 트랜잭션을 걸면 생성 작업이 커밋 전 데이터를 못 볼 수 있다.
     */
    public Long create(Long ownerAccountId, String title, String content) {
        StudySource source = sourceRepository.save(StudySource.create(ownerAccountId, title, content, now()));
        submit(source);
        return source.getId();
    }

    /**
     * 메모리 실행기는 재시작하면 맡긴 생성을 잃어 자료가 GENERATING에 머문다. 기동 직후 다시 맡긴다.
     * ponytail: 인스턴스 하나를 전제한다. 여럿이면 같은 자료를 두 번 생성하니 DB 작업 큐(SKIP LOCKED 선점 + 재시도)로 옮긴다.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void resumeGenerating() {
        List<StudySource> stuck = sourceRepository.findByQuestionStatus(StudySource.QuestionStatus.GENERATING);
        if (!stuck.isEmpty()) {
            log.info("study question generation resumed. count={}", stuck.size());
        }
        stuck.forEach(this::submit);
    }

    private void submit(StudySource source) {
        executor.execute(() -> {
            try {
                generateQuestions(source);
            } catch (RuntimeException e) {
                log.error("study question generation failed. sourceId={}", source.getId(), e);
            }
        });
    }

    @Transactional(readOnly = true)
    public List<SourceSummary> list(Long ownerAccountId) {
        return sourceRepository.findByOwnerAccountIdOrderByIdDesc(ownerAccountId).stream()
            .map(source -> new SourceSummary(
                source.getId(), source.getTitle(), source.getQuestionStatus().name(), source.getCreatedAt()))
            .toList();
    }

    @Transactional(readOnly = true)
    public SourceDetail get(Long ownerAccountId, Long sourceId) {
        StudySource source = sourceRepository.getOwned(sourceId, ownerAccountId);
        List<QuestionView> questions = questionRepository.findBySourceIdOrderById(sourceId).stream()
            .map(question -> new QuestionView(question.getId(), question.getQuestion(), question.getEvidence()))
            .toList();
        return new SourceDetail(source.getId(), source.getTitle(), source.getContent(),
            source.getQuestionStatus().name(), source.getDraftedQuestionCount(), source.getDiscardedQuestionCount(),
            questions, emptyReason(source, questions), source.getCreatedAt());
    }

    /** LLM 호출은 트랜잭션 밖에서 하고, 결과 저장만 짧은 트랜잭션으로 묶는다. */
    private void generateQuestions(StudySource source) {
        String content = source.getContent();
        List<QuestionDraft> drafts = studyAssistant.draftQuestions(content, QUESTION_LIMIT);
        List<QuestionDraft> usable = drafts.stream().filter(draft -> isUsable(content, draft)).toList();
        LocalDateTime now = now();

        transactionTemplate.executeWithoutResult(status -> {
            // 원래 작업과 기동 직후 복구가 같은 자료를 함께 맡을 수 있다. 동시에 돌면 @Version이, 차례로 돌면 이 검사가 두 번째 저장을 막는다.
            StudySource managed = sourceRepository.findById(source.getId()).orElseThrow();
            if (managed.getQuestionStatus() != StudySource.QuestionStatus.GENERATING) {
                return;
            }
            usable.stream().limit(QUESTION_LIMIT).forEach(draft -> questionRepository.save(
                StudyQuestion.create(source, draft.question(), draft.evidence(), now)));
            managed.questionsReady(drafts.size(), drafts.size() - usable.size());
        });
    }

    /** 문제가 0개면 왜 그런지 알려 준다. 초안이 하나도 없으면 LLM이 응답하지 않은 것이다. */
    private static String emptyReason(StudySource source, List<QuestionView> questions) {
        if (source.getQuestionStatus() != StudySource.QuestionStatus.READY || !questions.isEmpty()) {
            return null;
        }
        int drafted = source.getDraftedQuestionCount();
        if (drafted == 0) {
            return "AI가 응답하지 않았어요. 잠시 뒤 다시 올려 주세요.";
        }
        return "AI가 낸 문제 " + drafted + "개가 문서와 맞지 않아 모두 뺐어요.";
    }

    // 길이 상한은 study_questions 컬럼 길이와 같다.
    private static boolean isUsable(String content, QuestionDraft draft) {
        return draft.question() != null && !draft.question().isBlank() && draft.question().length() <= 500
            && draft.evidence() != null && draft.evidence().length() <= 1000
            && EvidenceVerifier.isQuoted(content, draft.evidence());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
```

`study/src/main/java/dev/iamrat/study/presentation/StudyController.java` 전체:

```java
package dev.iamrat.study.presentation;

import dev.iamrat.core.account.UserPrincipal;
import dev.iamrat.core.openapi.OpenApiSecurityPolicy;
import dev.iamrat.study.application.StudySourceService;
import dev.iamrat.study.application.StudySourceService.SourceDetail;
import dev.iamrat.study.application.StudySourceService.SourceSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/study")
@OpenApiSecurityPolicy(OpenApiSecurityPolicy.Scheme.JWT)
@RequiredArgsConstructor
public class StudyController {

    private final StudySourceService sourceService;

    public record SourceRequest(
        @NotBlank(message = "제목은 필수입니다")
        @Size(max = 100, message = "제목은 100자 이하여야 합니다")
        String title,
        @NotBlank(message = "자료 내용은 필수입니다")
        @Size(max = 20000, message = "자료는 20000자 이하여야 합니다")
        String content
    ) {
    }

    public record IdResponse(Long id) {
    }

    @PostMapping("/sources")
    public ResponseEntity<IdResponse> createSource(
        @RequestBody @Valid SourceRequest request,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        Long id = sourceService.create(user.getAccountId(), request.title(), request.content());
        return ResponseEntity.status(HttpStatus.CREATED).body(new IdResponse(id));
    }

    @GetMapping("/sources")
    public List<SourceSummary> getSources(@AuthenticationPrincipal UserPrincipal user) {
        return sourceService.list(user.getAccountId());
    }

    @GetMapping("/sources/{sourceId:\\d+}")
    public SourceDetail getSource(@PathVariable Long sourceId, @AuthenticationPrincipal UserPrincipal user) {
        return sourceService.get(user.getAccountId(), sourceId);
    }
}
```

- [ ] **Step 9: 지운 열과 표를 마이그레이션으로 지운다**

`app/src/main/resources/db/migration/V0001__study_remove_unused_features.sql`:

```sql
-- Owner: study
-- Purpose: 단순 흐름에 없는 학습 기능(빈 페이지 정리·가르치기·꼬리질문·직접 만든 문제·기록·잔디·게이트 지표·
--          규칙 문제·간격 반복)의 표와 열을 지운다(ADR-009).
-- Tables: study_records(삭제), study_sources(recall_box·recall_due_at 삭제), study_questions(origin·box·due_at 삭제)
-- Compatibility: 지운 표와 열의 데이터는 버린다. 운영 DB에는 학습 표가 아직 없고, 로컬 학습 데이터는 버려도 된다.
-- Rollback: V0000의 정의로 표와 열을 다시 만든다. 지운 데이터는 돌아오지 않는다.
-- Verification: 빈 DB에 V0000~V0001을 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

DROP TABLE public.study_records;

DROP INDEX public.idx_study_sources_owner_recall_due;
ALTER TABLE public.study_sources
    DROP COLUMN recall_box,
    DROP COLUMN recall_due_at;

DROP INDEX public.idx_study_questions_owner_due;
ALTER TABLE public.study_questions
    DROP CONSTRAINT study_questions_origin_check,
    DROP COLUMN origin,
    DROP COLUMN box,
    DROP COLUMN due_at;
```

- [ ] **Step 10: 테스트가 통과하는지 본다**

Run: `./gradlew :study:test :ai:test`
Expected: PASS. study는 `StudyFlowTest` 9개와 `EvidenceVerifierTest`, ai는 남은 테스트가 통과한다.

- [ ] **Step 11: 읽기 스모크 테스트에서 지운 경로를 뺀다**

`app/src/test/java/dev/iamrat/app/ReadEndpointSmokeTest.java`의 목록에서 `"/api/study/today", "/api/study/stats", "/api/study/records"`를 지운다. 바뀐 줄:

```java
            "/api/study/sources", "/api/study/sources/" + sourceId)) {
```

- [ ] **Step 12: 화면을 남은 기능에 맞춘다**

`app/src/main/resources/static/study.html` 전체를 아래로 바꾼다. 남는 화면은 셋이다: 텍스트 올리기, 자료 목록, 자료 상세(문제와 근거, 생성 중이면 2초마다 다시 읽기).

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
  --sans:'IBM Plex Sans KR',-apple-system,'Apple SD Gothic Neo',system-ui,sans-serif;
  --mono:'IBM Plex Mono','IBM Plex Sans KR',ui-monospace,Menlo,monospace;
}
@media (prefers-color-scheme: dark) {
  :root {
    --ground:#0d1415; --surface:#131c1d; --surface-2:#1a2526;
    --ink:#e5eded; --ink-2:#a1b3b3; --ink-3:#6d8182;
    --rule:#253334; --rule-soft:#1c2829;
    --accent:#52b5bc; --accent-ink:#0d1415; --accent-soft:#15302f;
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
.btn{border:1px solid var(--rule);background:var(--surface);color:var(--ink);padding:.38rem .85rem;border-radius:3px;font-size:.85rem}
.btn:hover{border-color:var(--accent);color:var(--accent)}
.btn.primary{background:var(--accent);border-color:var(--accent);color:var(--accent-ink)}
.btn.primary:hover{opacity:.9;color:var(--accent-ink)}
.btn:disabled{opacity:.5;cursor:wait}
.btn:focus-visible{outline:2px solid var(--accent);outline-offset:2px}
.cards{display:flex;flex-direction:column;gap:1px;background:var(--rule-soft);border:1px solid var(--rule)}
.card{background:var(--surface);padding:1rem 1.15rem;display:block;color:var(--ink)}
a.card:hover{background:var(--surface-2)}
.badges{display:flex;gap:.35rem;margin-bottom:.25rem;flex-wrap:wrap;align-items:center}
.badge{font-family:var(--mono);font-size:.6rem;font-weight:600;letter-spacing:.08em;text-transform:uppercase;padding:.14em .5em;border-radius:2px;background:var(--surface-2);color:var(--ink-2)}
.badge.cat{background:var(--accent-soft);color:var(--accent)}
.card h3{margin:0 0 .2rem;font-size:1.02rem;font-weight:600;letter-spacing:-.01em}
.meta{font-size:.76rem;color:var(--ink-3);display:flex;gap:.7rem;flex-wrap:wrap}
.empty{padding:3rem 1rem;text-align:center;color:var(--ink-3);background:var(--surface);border:1px solid var(--rule)}
article.post{background:var(--surface);border:1px solid var(--rule);padding:1.2rem 1.3rem}
article.post h1{font-size:1.4rem;font-weight:700;letter-spacing:-.02em;line-height:1.3;margin:.3rem 0 .4rem}
.evidence{border-left:3px solid var(--accent);background:var(--accent-soft);padding:.55rem .8rem;white-space:pre-wrap;font-size:.88rem;margin:.5rem 0 .8rem}
.row{display:flex;gap:.5rem;align-items:center;flex-wrap:wrap}
.muted{color:var(--ink-3);font-size:.8rem}
.source-body{white-space:pre-wrap;font-size:.86rem;max-height:20rem;overflow:auto;background:var(--surface-2);padding:.8rem;border-radius:3px;margin-top:.5rem}
h2.sect{font-size:1rem;border-bottom:1px solid var(--ink);padding-bottom:.4rem;margin:1.6rem 0 .8rem}
form.wform{background:var(--surface);border:1px solid var(--rule);padding:1.2rem 1.3rem;display:flex;flex-direction:column;gap:.6rem}
form.wform label{font-family:var(--mono);font-size:.66rem;letter-spacing:.12em;text-transform:uppercase;color:var(--ink-3)}
textarea,input[type=text],input[type=password]{font-family:var(--sans);font-size:.9rem;border:1px solid var(--rule);background:var(--surface);color:var(--ink);border-radius:3px;padding:.55rem .7rem;width:100%}
textarea:focus,input:focus{outline:2px solid var(--accent);outline-offset:-1px}
textarea{resize:vertical;min-height:4.5rem}
dialog{border:1px solid var(--rule);border-radius:4px;background:var(--surface);color:var(--ink);padding:1.5rem 1.6rem;max-width:20rem;width:90%}
dialog::backdrop{background:rgba(0,0,0,.45)}
dialog h3{margin:0 0 .8rem;font-size:1.05rem}
dialog form{display:flex;flex-direction:column;gap:.6rem}
#toast{position:fixed;bottom:1.2rem;left:50%;transform:translateX(-50%);background:var(--ink);color:var(--ground);padding:.55rem 1.1rem;border-radius:4px;font-size:.85rem;opacity:0;transition:opacity .2s;pointer-events:none;max-width:90%}
#toast.show{opacity:1}
.back{font-size:.82rem;display:inline-block;margin-bottom:.7rem}
.loading{padding:2.2rem;text-align:center;color:var(--ink-3);font-family:var(--mono);font-size:.8rem}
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
  <form id="loginForm">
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
const $ = (s,el=document)=>el.querySelector(s);
const esc = s => String(s??'').replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const dt = s => s ? s.replace('T',' ').slice(0,16) : '';
let toastT;
function toast(msg){ const t=$('#toast'); t.textContent=msg; t.classList.add('show'); clearTimeout(toastT); toastT=setTimeout(()=>t.classList.remove('show'),2600); }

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

function route(){
  if (!token()) {
    $('#app').innerHTML = `<div class="empty">로그인하면 내가 올린 자료로 학습할 수 있어요.<br><br>
      <button class="btn primary" onclick="loginDlg.showModal()">로그인</button></div>`;
    return;
  }
  const m = (location.hash || '#/').match(/^#\/sources\/(\d+)$/);
  if (m) return viewSource(+m[1]);
  return viewSources();
}
window.addEventListener('hashchange', route);

/* ---------- 내 자료: 올리기 · 목록 ---------- */
// 응답을 기다린 뒤에는 요청을 보낸 화면의 노드가 아직 붙어 있을 때만 그린다. 그사이 다른 화면으로 갔으면 그 화면을 덮지 않는다.
async function viewSources(){
  $('#app').innerHTML = `<form class="wform" id="srcForm">
      <label>새 자료</label>
      <input type="text" id="srcTitle" placeholder="제목 (예: 트랜잭션 격리 수준)" maxlength="100" required>
      <textarea id="srcContent" rows="9" maxlength="20000" required placeholder="공부할 내용을 붙여넣으세요."></textarea>
      <div class="row"><span class="spacer"></span><button class="btn primary" type="submit">올리기</button></div>
    </form>
    <h2 class="sect">내 자료</h2>
    <div id="srcList" class="loading">LOADING…</div>`;
  const form = $('#srcForm'), el = $('#srcList');
  form.onsubmit = async e => {
    e.preventDefault();
    try {
      const r = await post('/api/study/sources', { title: $('#srcTitle').value, content: $('#srcContent').value });
      toast('자료를 올렸어요');
      if (form.isConnected) location.hash = `#/sources/${r.id}`;
    } catch(err){ toast(err.message); }
  };
  try {
    const list = await api('/api/study/sources');
    if (!el.isConnected) return;
    el.className = list.length ? 'cards' : 'empty';
    el.innerHTML = list.length ? list.map(s => `<a class="card" href="#/sources/${s.id}">
        <div class="badges"><span class="badge ${s.questionStatus === 'READY' ? 'cat' : ''}">${s.questionStatus === 'READY' ? '문제 준비됨' : '문제 만드는 중'}</span></div>
        <h3>${esc(s.title)}</h3><div class="meta">${dt(s.createdAt)}</div></a>`).join('')
      : '아직 올린 자료가 없어요.';
  } catch(e){ if (el.isConnected) el.textContent = e.message; }
}

/* ---------- 자료 상세: 문제와 근거 ---------- */
let pollT;
async function viewSource(id){
  clearTimeout(pollT);
  $('#app').innerHTML = '<div class="loading">LOADING…</div>';
  const loading = $('#app').firstElementChild;
  let s;
  try { s = await api(`/api/study/sources/${id}`); } catch(e){ if (loading.isConnected) $('#app').innerHTML = `<div class="empty">${esc(e.message)}</div>`; return; }
  if (!loading.isConnected) return;
  $('#app').innerHTML = `<a class="back" href="#/">← 내 자료</a>
    <article class="post">
      <div class="badges" id="srcBadges"></div>
      <h1>${esc(s.title)}</h1>
      <details><summary class="muted">원문 보기</summary><div class="source-body">${esc(s.content)}</div></details>
    </article>
    <h2 class="sect">문제</h2>
    <section id="questions"></section>`;
  render(s);
  const badges = $('#srcBadges');
  const poll = async () => {
    if (!badges.isConnected) return;
    const next = await api(`/api/study/sources/${id}`).catch(() => null);
    if (!badges.isConnected) return;
    if (!next || next.questionStatus === 'GENERATING') { pollT = setTimeout(poll, 2000); return; }
    render(next);
  };
  if (s.questionStatus === 'GENERATING') pollT = setTimeout(poll, 2000);
}
function render(s){
  $('#srcBadges').innerHTML = s.questionStatus === 'GENERATING'
    ? '<span class="badge cat">문제 만드는 중…</span>'
    : `<span class="badge cat">문제 ${s.questions.length}개</span>` + (s.discardedQuestionCount
      ? `<span class="badge" title="AI가 낸 문제 중 근거가 자료에 그대로 없거나 너무 길어서 뺀 수">${s.discardedQuestionCount}개 뺌</span>` : '');
  const el = $('#questions');
  if (s.questionStatus === 'GENERATING') {
    el.innerHTML = '<div class="loading">AI가 자료를 읽고 문제를 만드는 중… 근거 문장이 자료에 그대로 있는 문제만 남깁니다.</div>';
    return;
  }
  el.innerHTML = s.questions.length
    ? `<div class="cards">${s.questions.map(q => `<div class="card"><h3>${esc(q.question)}</h3><div class="evidence">${esc(q.evidence)}</div></div>`).join('')}</div>`
    : `<div class="empty">${esc(s.emptyReason || '아직 문제가 없어요.')}</div>`;
}

renderAuth();
route();
</script>
</body>
</html>
```

- [ ] **Step 13: ADR-009를 쓰고 ADR-008에 대체 표시를 단다**

`docs/decisions/adr-009-simplify-learning-flow.md`:

```markdown
# ADR-009 학습 흐름을 업로드 → 문제 → 틀린 문제 복습으로 줄이고 게시판을 분리

상태: **Accepted** (2026-10-19). [ADR-008](./adr-008-switch-to-learning-platform.md)의 학습 활동 구성과 확장 게이트를 대체한다. ADR-008의 원칙은 그대로 둔다: LLM은 채점하지 않는다, 근거는 자료에 그대로 있다, 복습 경로는 LLM을 부르지 않는다, 라이선스를 확인하지 않은 외부 콘텐츠를 적재하지 않는다.

## 배경

- 도메인을 학습 플랫폼으로 바꾼 이유는 저작권 하나다. 뉴스 서비스는 서비스가 남의 기사를 가져와 공개했기 때문에 멈췄다. 사용자가 올린 자료를 올린 사람만 보면 그 구조가 생기지 않는다.
- ADR-008은 "11일 중 8일 이상 사용 등 세 기준을 넘어야 확장한다"는 게이트를 두었다. 이 게이트는 돌리지 않았다.
  - 로드맵의 검증 단계였을 뿐 방향을 정한 기준이 아니었다.
  - 실제 사용은 1~2일, 복습은 0회였다.
  - 판정에 쓰지 않는다.
- 2026-10-19 제품 흐름을 다시 정했다.
  - 흐름: 문서 업로드 또는 텍스트 업로드 → 문제 생성 → 틀린 문제 저장 → 히스토리에서 복습하기
  - 채점: 문제를 만들 때 같이 나온 정답 용어와 비교한다.
  - 에디터·형광펜·LLM에게 물어보기·내보내기는 그 뒤에 한다.
- 게시판은 `release/postforge`에서 기술 블로그로 따로 이어 간다.

## 결정

- 학습 흐름: 업로드 → 문제 생성 → 풀기·채점 → 틀린 문제 → 히스토리 복습.
- 채점: 정답 용어와 비교해 결정적으로 한다. LLM은 채점하지 않는다는 ADR-008의 원칙과 맞는다.
- 지우는 것은 아래 표와 같다.

| 지운 것 | 이유 |
| --- | --- |
| 빈 페이지 정리(자료별 일정·언급 제안) | 새 흐름에 없다. 핵심 항목을 마크다운 기호로 찾아서, 파일에서 뽑은 문서에는 맞지 않는다 |
| 가르치기(AI 학생 질문) | 새 흐름에 없다 |
| 꼬리질문 | 새 흐름에 없다 |
| 직접 만든 문제 | 새 흐름에 없다 |
| 기록·잔디·게이트 지표 | 게이트를 돌리지 않으니 지표가 필요 없다. 기록을 볼 화면도 없다 |
| 규칙 문제(LLM 대체 경로) | 질문 안에 근거가 그대로 들어가거나 근거가 제목 한 줄뿐이라 복습에 쓸 수 없다. LLM이 응답하지 않으면 문제 0개와 그 이유를 보여 준다 |
| 간격 반복과 자가 채점 | 정답 용어 채점과 히스토리의 복습하기가 그 역할을 맡는다 |
| 게시판(게시글·댓글·좋아요·조회수·내 프로필 API) | `release/postforge`의 기술 블로그로 옮긴다. 학습 앱은 쓰지 않는다 |

## 결과

- 학습 표는 `study_sources`, `study_questions` 둘이 된다.
- 게시판 표는 이 앱의 DB에서 지운다. 그래서 기술 블로그 앱과 DB를 함께 쓰면 안 된다.
- 나중 단계(에디터·형광펜·LLM에게 물어보기·내보내기)의 목표 화면은 10/14 와이어프레임이다. 에디터가 생기면 올린 원문은 고치지 않고, 고치는 문서를 따로 둔다.
- 설계는 [단순 흐름 설계](../superpowers/specs/2026-10-19-study-simple-flow-design.md)에 있다.
```

`docs/decisions/adr-008-switch-to-learning-platform.md`의 상태 줄 끝(3번째 줄, `… 다른 뉴스 수집원은 찾지 않는다.`) 뒤에 한 문장을 붙인다.

```markdown
상태: **Accepted** (2026-10-02). [ADR-005](./adr-005-subscription-information-service.md)의 제품 정의를 대체한다. [ADR-007](./adr-007-remove-naver-news-source.md)이 미뤄 둔 "후속 수집원"에 대한 결정이기도 하다. 다른 뉴스 수집원은 찾지 않는다. 학습 활동 구성과 확장 게이트는 [ADR-009](./adr-009-simplify-learning-flow.md)가 대체한다(2026-10-19).
```

- [ ] **Step 14: 학습 쪽 문서를 지금 동작에 맞춘다**

`README.md`
- 3번째 줄:
  ```markdown
  > 사용자가 올린 자료로 학습하는 서비스 — 근거 문장이 자료에 그대로 있는 문제를 만든다
  ```
- 5~6번째 줄:
  ```markdown
  PostForge는 사용자가 올린 자료(텍스트)에서 근거 문장이 그대로 있는 문제를 만드는 학습 서비스의 백엔드입니다.
  LLM은 자료를 올릴 때 문제 초안을 만들 때만 부르고 채점하지 않습니다. 전환 근거와 원칙은 [ADR-008](./docs/decisions/adr-008-switch-to-learning-platform.md)과 [ADR-009](./docs/decisions/adr-009-simplify-learning-flow.md)에 있습니다.
  ```
- 12번째 줄(학습 행):
  ```markdown
  | 학습 | 근거 문장 검증 문제(LLM 초안 중 근거가 자료에 그대로 있는 것만 남김) (`/study.html`) |
  ```
- 15번째 줄(AI 행):
  ```markdown
  | AI | Spring AI, OpenAI-compatible LLM(로컬은 Ollama `qwen3:8b`). 문제 초안만 만들고 채점하지 않는다 |
  ```
- 18번째 줄:
  ```markdown
  뉴스 수집·자동 게시·데일리 종합, 그 시절의 초안 생성기·RAG 채팅·문서 적재·첨부파일은 ADR-008에 따라 지웠습니다. 빈 페이지 정리·가르치기·꼬리질문·직접 만든 문제·기록·잔디·규칙 문제·간격 반복은 ADR-009에 따라 지웠습니다.
  ```

`CLAUDE.md`
- 첫 문단(`사용자가 올린 자료로 학습하는 서비스. …`):
  ```markdown
  사용자가 올린 자료로 학습하는 서비스. 자료에서 근거 문장이 그대로 있는 문제를 만든다. LLM은 자료를 올릴 때 문제 초안을 만들 때만 부르고 채점하지 않는다. 전환 근거와 원칙은 [ADR-008](docs/decisions/adr-008-switch-to-learning-platform.md)·[ADR-009](docs/decisions/adr-009-simplify-learning-flow.md), 학습 API와 규칙은 [API 명세](docs/api/README.md#study)를 따른다.
  ```
- 모듈 표의 `ai`·`study` 행:
  ```markdown
  | `ai` | LLM 호출(`TextGenerationClient`, 프롬프트)과 `study`(학습 문제 초안) |
  | `study` | 사용자 자료 학습: 근거가 검증된 문제 (`/study.html`) |
  ```

`docs/README.md`
- 3번째 줄:
  ```markdown
  PostForge는 사용자가 올린 자료로 학습하는 서비스입니다. 근거 문장이 자료에 그대로 있는 문제를 만듭니다([ADR-008](./decisions/adr-008-switch-to-learning-platform.md), [ADR-009](./decisions/adr-009-simplify-learning-flow.md)).
  ```

`docs/policy.md`
- `## AI Cost`부터 파일 끝까지를 아래로 바꾼다.

```markdown
## AI Cost

> Current: 학습 문제 초안 생성, public read path AI 호출 금지, LLM 결과의 근거 검증(LLM 없이 결정적으로 처리), shared `TextGenerationClient` metric/log.

PostForge의 AI 정책은 기능보다 비용 통제를 우선한다. AI는 모든 요청의 기본 동작이 아니라 명시적으로 실행되는 작업이다.

### Current Invariants

- 게시글 목록·상세·댓글 조회는 AI를 호출하지 않는다.
- 사용자 AI 기능은 인증된 사용자가 자료를 올릴 때만 실행한다(문제 초안 생성 1회).
- 학습 자료 목록·상세 조회는 AI를 호출하지 않는다. LLM을 부르는 study 경로는 문제 생성뿐이다.
- 학습 AI의 결과는 채점에 쓰지 않는다. 문제는 근거 문장이 자료에 그대로 있어야 저장된다(ADR-008).
- 현재 호출은 shared `TextGenerationClient`의 metric/log 대상이다.

### Current AI Boundary

AI를 사용하지 않는 조회와 모델 생성 요청을 구분한다.

- DB 조회는 AI 호출이 아니다.
- 학습 문제 초안 생성은 AI 호출이다.
```

`docs/architecture/flows.md`
- `## AI` 절(21~25번째 줄) 본문:

```markdown
## AI

LLM은 `core`의 `StudyAssistant` port 뒤에서 실행하며 provider와 model은 실행 설정으로 선택한다. 호출 지점은 학습 문제 초안뿐이다.

LLM adapter는 장애 시 null을 반환하고 metric을 남긴다. 학습 쪽은 이를 빈 초안 목록으로 받아 문제 0개로 끝내고, 응답이 없었다고 알린다. LLM 출력은 문제 초안으로만 쓰고, 근거 문장이 자료에 그대로 있어야 저장한다([Study](#study)).
```

- `## Study`부터 파일 끝까지:

````markdown
## Study

`study`는 사용자가 올린 자료로 문제를 만드는 흐름을 소유한다. LLM은 `core`의 `StudyAssistant` port 뒤에 있고 `ai`가 구현한다. 원칙은 [ADR-008](../decisions/adr-008-switch-to-learning-platform.md)·[ADR-009](../decisions/adr-009-simplify-learning-flow.md), endpoint와 규칙은 [API 문서](../api/README.md#study)를 따른다.

```text
자료 업로드(커밋) -> 메모리 실행기: LLM 문제 초안 -> 근거 검증 -> 문제 저장 + READY
                                    (초안 없음·전부 버림) -> 문제 0개 + 이유
```

- LLM 호출은 트랜잭션 밖에서 하고 결과 저장만 짧은 트랜잭션으로 묶는다.
- LLM 출력은 문제 초안으로만 쓰고, 문제는 근거 문장이 자료에 그대로 있어야 저장된다. 다른 문제로 대신 채우지 않는다.
- 문제 생성은 자료 저장을 커밋한 뒤 메모리 실행기에서 돈다.
  - 재시작으로 잃은 생성은 기동 직후(`ApplicationReadyEvent`) `GENERATING` 자료를 다시 맡겨 잇는다.
  - 원래 작업과 복구가 겹쳐도 `StudySource`의 `@Version`과 상태 검사 덕분에 저장은 한 번만 된다.
  - 인스턴스 하나를 전제한다. 여럿이면 DB 작업 큐로 옮긴다.
````

`docs/architecture/module-dependencies.md`
- 모듈 책임 표의 `ai`·`study` 행:
  ```markdown
  | `ai` | 학습 문제 초안, LLM 설정 |
  | `study` | 사용자 자료, 근거가 검증된 문제 |
  ```
- 주요 연결 경계 표의 `study ↔ AI` 행:
  ```markdown
  | `study` ↔ AI | `study`는 `ai` 대신 `core`의 `StudyAssistant` port를 사용한다. LLM 출력의 근거 검증은 `study`가 결정적으로 맡는다. |
  ```

`docs/database/schema-ownership.md`
- Relational Tables 표의 study 행 셋을 아래 둘로 바꾼다.
  ```markdown
  | `study` | `study_sources` | `study/domain/StudySource.java` | 사용자가 올린 학습 자료, 문제 생성 상태, LLM 문제 초안 수와 버린 수, 원래 생성과 재시작 복구의 이중 저장을 막는 낙관적 잠금 `version` |
  | `study` | `study_questions` | `study/domain/StudyQuestion.java` | 근거가 자료에 그대로 있는 문제, 낙관적 잠금 `version` |
  ```
- 마이그레이션 규칙의 둘째 문단 첫 문장들(`현재 이력은 \`V0000\` 하나다(…). … 이후 스키마 변경은 \`V0001\`부터 순번으로 쌓는다.`):
  ```markdown
  이력은 `V0000` baseline에서 시작한다(2026-09-30 재베이스라인, ADR-007. 2026-10-02 뉴스 퇴역 끝에 학습 표를 합쳐 동결, ADR-008). 이후 스키마 변경은 `V0001`부터 순번으로 쌓는다. `V0001`은 단순 흐름에 없는 학습 표·열을 지웠다(2026-10-19, ADR-009).
  ```
- 셋째 문단의 `` `V0000`을 적용하고 ``를 `` `db/migration` 전체를 적용하고 ``로 바꾼다.

`docs/api/README.md`
- 5번째 줄은 그대로 둔다(화면 경로는 Task 2에서 바꾼다).
- `## Study`부터 파일 끝까지를 아래로 바꾼다. 바로 위의 `<a id="study"></a>` 줄은 남긴다.

```markdown
## Study

사용자가 올린 자료로 학습한다. LLM은 문제 초안만 만들고 채점하지 않는다. 모든 데이터는 계정 소유이며, 남의 자료는 `403`이 아니라 `404`로 숨긴다.

### 엔드포인트

| Endpoint | Auth | Parameters — 필요한 이유 | Success | Fail |
| --- | --- | --- | --- | --- |
| `POST /api/study/sources` | USER | body `SourceRequest` — 학습할 자료. 저장 직후 문제 생성을 비동기로 시작 | `201 IdResponse`; 상태는 `GENERATING` | `400 VALIDATION_ERROR`; 인증 `401/403` |
| `GET /api/study/sources` | USER | 없음 | `200 List<SourceSummary>` 최신순 | 인증 `401/403` |
| `GET /api/study/sources/{sourceId}` | USER | path `sourceId` | `200 SourceDetail`; 생성이 끝나면 `questionStatus=READY` | 남의 자료·없는 자료 `404 SOURCE_NOT_FOUND` |

### 요청 DTO와 파라미터 이유

| DTO.field | 제약 | 필요한 이유 |
| --- | --- | --- |
| `SourceRequest.title` | 필수, 100자 이하 | 목록에 표시 |
| `SourceRequest.content` | 필수, 20000자 이하 | 문제와 근거 검증의 원문. LLM에는 앞 4000자만 보낸다 |

### 응답 DTO

| DTO | 필드 |
| --- | --- |
| `IdResponse` | `id` |
| `SourceSummary` | `id`, `title`, `questionStatus`, `createdAt` |
| `SourceDetail` | `id`, `title`, `content`, `questionStatus`, `draftedQuestionCount`(LLM이 낸 문제 초안 수), `discardedQuestionCount`(쓸 수 없어 버린 초안 수. 근거가 자료에 그대로 없거나 문제 500자·근거 1000자 상한을 넘은 것), `questions`, `emptyReason`(생성이 끝나 `READY`인데 문제가 0개일 때의 이유. 생성 중이거나 문제가 있으면 null), `createdAt` |
| `QuestionView` | `id`, `question`, `evidence` |

### 규칙

| 규칙 | 내용 |
| --- | --- |
| 문제 생성 | 자료 저장을 커밋한 뒤 메모리 실행기에서 LLM을 부른다. 근거가 자료에 그대로 없거나(공백·NFC 차이는 무시, 공백 정리 후 8자 이상) 길이 상한을 넘는 초안은 버리고 그 수를 남긴다. 남은 초안은 8개까지 저장한다. 초안이 0개면 `emptyReason`은 "AI가 응답하지 않았어요. 잠시 뒤 다시 올려 주세요."이고, 초안을 모두 버렸으면 버린 수를 알린다 |
| 재시작 | 생성은 메모리 실행기에서 돌아 재시작하면 사라진다. 기동 직후 `GENERATING`에 머문 자료의 생성을 다시 맡긴다(인스턴스 하나 전제). 같은 자료의 생성이 두 번 돌아도 저장은 `GENERATING`일 때 한 번만 한다 |

### 주요 enum

| Enum | 값 |
| --- | --- |
| `QuestionStatus` | `GENERATING`, `READY` |
```

- [ ] **Step 15: 전체 테스트를 돌린다**

Run: `./gradlew test`
Expected: PASS. 게시판 테스트도 아직 그대로 통과한다(게시판은 Task 2에서 지운다).

- [ ] **Step 16: 커밋한다**

```bash
git add -A study ai core app/src/main/resources/db/migration/V0001__study_remove_unused_features.sql \
  app/src/main/resources/static/study.html app/src/test/java/dev/iamrat/app/ReadEndpointSmokeTest.java \
  docs README.md CLAUDE.md
git commit -F - <<'EOF'
refactor(study): 단순 흐름에 없는 학습 기능 삭제

- 빈 페이지 정리·가르치기·꼬리질문·직접 만든 문제·기록·잔디·게이트 지표 삭제
- 규칙 문제 대체 삭제, LLM이 응답하지 않으면 문제 0개와 이유 표시
- 간격 반복과 자가 채점 삭제
- V0001로 study_records 표와 recall·origin·box·due_at 열 삭제
- ADR-009 추가, ADR-008에 대체 표시
- 화면·API·흐름·정책·스키마 문서를 남은 동작에 맞춤
EOF
```

---

### Task 2: 게시판 제거 (V0002)

**Files:** 위 File Structure의 Task 2 목록

**Interfaces:**
- Consumes: Task 1이 남긴 study 코드(바뀌지 않는다)
- Produces: 모듈은 `app`, `core`, `support`, `auth`, `ai`, `study` 여섯이다. 화면은 `/`(`index.html`) 하나다.

- [ ] **Step 1: 모듈 경계 테스트에서 board를 뺀다(실패하는 기대부터)**

`app/src/test/java/dev/iamrat/app/architecture/ModuleBoundaryTest.java`의 두 상수를 아래로 바꾼다.

```java
    private static final List<String> MODULES = List.of(
        "app", "core", "support", "auth", "ai", "study"
    );

    private static final Map<String, Set<String>> ALLOWED_MODULE_DEPENDENCIES = Map.ofEntries(
        Map.entry("app", Set.of("core", "support", "auth", "ai", "study")),
        Map.entry("core", Set.of()),
        Map.entry("support", Set.of("core")),
        Map.entry("auth", Set.of("core", "support")),
        Map.entry("ai", Set.of("core")),
        Map.entry("study", Set.of("core"))
    );
```

Run: `./gradlew :app:test --tests dev.iamrat.app.architecture.ModuleBoundaryTest`
Expected: FAIL. app이 아직 board에 의존한다(`module 'app' may only depend on …`).

- [ ] **Step 2: board 모듈과 그것만 쓰던 코드를 지운다**

```bash
git rm -r -q board
git rm -q core/src/main/java/dev/iamrat/core/account/{AccountProfile,AccountProfileDetails,AccountProfileManager,AccountProfileReader}.java \
  core/src/main/java/dev/iamrat/core/global/dto/PageResponse.java \
  core/src/test/java/dev/iamrat/core/global/dto/PageResponseTest.java \
  auth/src/main/java/dev/iamrat/auth/account/application/{AccountProfileManagerAdapter,AccountProfileReaderAdapter}.java \
  auth/src/test/java/dev/iamrat/auth/account/application/{AccountProfileManagerAdapterTest,AccountProfileReaderAdapterTest}.java \
  app/src/main/java/dev/iamrat/app/config/scheduling/SchedulingConfig.java
grep -rnE 'AccountProfile|PageResponse|EnableScheduling|@Scheduled|dev\.iamrat\.board' \
  --include='*.java' core auth app support ai study | grep -v /build/
grep -rn 'org.springframework.data' core/src
```

Expected: 두 `grep` 모두 아무것도 찍지 않는다. 무언가 찍히면 그 참조부터 정리한다.

- [ ] **Step 3: 빌드 설정에서 board를 뺀다**

`settings.gradle`:

```groovy
include(
        ":ai",
        ":app",
        ":support",
        ":core",
        ":auth",
        ":study"
)
```

`app/build.gradle`에서 `implementation project(':board')` 줄을 지운다.

`core/build.gradle`에서 `api 'org.springframework.data:spring-data-commons'` 줄을 지운다. `PageResponse`가 이 의존성의 유일한 이유였다.

- [ ] **Step 4: app의 보안·OpenAPI 설정에서 게시판 경로를 지운다**

`app/src/main/java/dev/iamrat/app/config/security/PostForgeAuthorizationRules.java`의 네 배열:

```java
    private static final String[] PUBLIC = {
            "/",
            "/index.html",
            "/auth.js",
            "/favicon.ico",
            "/v3/api-docs/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/webjars/**",
            "/oauth2/**",
            "/login/oauth2/**"
    };

    private static final String[] PUBLIC_POST = {
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/token/reissue",
            "/api/auth/oauth2/exchange",
            "/api/auth/email/send"
    };

    private static final String[] PUBLIC_GET = {
            "/api/auth/email/verify"
    };

    private static final String[] USER_OR_ADMIN = {
            "/api/auth/logout",
            "/api/user/account",
            "/api/user/account/**",
            "/api/study/**"
    };
```

`app/src/main/java/dev/iamrat/app/config/openapi/PostForgeOpenApiRoutes.java`:

```java
package dev.iamrat.app.config.openapi;

import java.util.Arrays;
import java.util.stream.Stream;

final class PostForgeOpenApiRoutes {
    static final String[] AUTH = {
            "/api/auth/**",
            "/api/user/account",
            "/api/user/account/**",
            "/api/admin/accounts/**"
    };
    static final String[] STUDY = {
            "/api/study/**"
    };
    // 그룹을 더할 때 all에서 빠뜨리지 않도록 모듈 그룹을 합쳐 만든다.
    static final String[] ALL = Stream.of(AUTH, STUDY)
            .flatMap(Arrays::stream)
            .toArray(String[]::new);

    private PostForgeOpenApiRoutes() {
    }
}
```

`app/src/main/java/dev/iamrat/app/config/openapi/PostForgeOpenApiGroups.java`에서 `boardApi()` 빈 메서드를 통째로 지운다.

- [ ] **Step 5: 화면을 하나로 합친다**

```bash
git rm -q app/src/main/resources/static/index.html
git mv app/src/main/resources/static/study.html app/src/main/resources/static/index.html
```

`app/src/main/resources/application.yml`의 Redis timeout 주석:

```yaml
      # 지정하지 않으면 Lettuce 기본 60초를 기다린다. 장애 중 로그인 요청이 스레드를 붙잡지 않게 짧게 끊는다.
```

`app/src/main/resources/static/auth.js`의 2~3번째 줄 주석:

```js
// index.html이 쓰는 인증. refresh cookie(경로 /api/auth)와 localStorage(pf.token·pf.name·pf.session)로
// 로그인·로그아웃·재발급을 처리한다. 인증 상태가 바뀌면 window에 'pf-auth' 이벤트를 보낸다.
```

- [ ] **Step 6: app 테스트에서 게시판을 뺀다**

`app/src/test/java/dev/iamrat/app/config/security/SecurityConfigRegressionTest.java`
- 테스트 메서드 7개를 지운다: `getPostDetail_allowsAnonymousAccess`, `getComments_allowsAnonymousAccess`, `createPost_rejectsAnonymousAccess`, `createPost_allowsUserRole`, `likePost_rejectsAdminRole`, `deletePost_allowsAdminRole`, `updateComment_allowsUserRole`.
- 중첩 클래스 `DummyPostController`, `DummyCommentController`와 `@Import`의 두 항목을 지운다.
- 쓰지 않게 된 import를 지운다: `DeleteMapping`, `PathVariable`, `PutMapping`, `static …MockMvcRequestBuilders.delete`.
- 아래 세 테스트를 바꾼다.

```java
    @Test
    @DisplayName("인증 스크립트는 로그인 전에도 받는다")
    void sharedAuthScript_isPublic() throws Exception {
        mockMvc.perform(get("/auth.js"))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("학습 화면은 로그인 전에도 열린다")
    void studyPage_isPublic() throws Exception {
        mockMvc.perform(get("/index.html"))
            .andExpect(status().isOk());
    }
```

```java
    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("명시되지 않은 경로는 인증된 사용자도 차단한다")
    void undeclaredRoute_deniesAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/undeclared-route"))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/undeclared"))
            .andExpect(status().isForbidden());
    }
```

`app/src/test/java/dev/iamrat/app/config/security/CorsConfigTest.java`의 요청 경로 `"/api/posts"`를 `"/api/study/sources"`로 바꾼다.

`app/src/test/java/dev/iamrat/app/ReadEndpointSmokeTest.java`의 `readEndpointsWorkWithoutOpenInView` 메서드 전체:

```java
    @Test
    @DisplayName("OSIV를 꺼도 계정·학습 읽기 API가 모두 200이다")
    void readEndpointsWorkWithoutOpenInView() throws Exception {
        assertThat(context.getBeansOfType(OpenEntityManagerInViewInterceptor.class)).isEmpty();
        Account account = accountCommandService.createGeneralAccount("smokeuser", "Smoke1234!", "smoke@test.local", "스모크");
        String bearer = "Bearer " + tokenIssuer.generateAccessToken(account.getId(), AccountAuthorityMapper.toAuthorityNames(account));

        long sourceId = createdId(post("/api/study/sources"), bearer, """
            {"title":"격리 수준","content":"READ COMMITTED는 문장마다 새 스냅샷을 쓰고, REPEATABLE READ는 트랜잭션을 시작할 때 만든 스냅샷을 끝까지 쓴다."}""");

        Map<String, Integer> failures = new LinkedHashMap<>();
        for (String path : List.of("/api/user/account", "/api/study/sources", "/api/study/sources/" + sourceId)) {
            record(failures, path + " (로그인)", mockMvc.perform(get(path).header(AUTHORIZATION, bearer)).andReturn().getResponse().getStatus());
        }

        assertThat(failures).isEmpty();
    }
```

- [ ] **Step 7: 게시판 표를 지우는 마이그레이션을 쓴다**

`app/src/main/resources/db/migration/V0002__remove_board_tables.sql`:

```sql
-- Owner: app
-- Purpose: 게시판을 release/postforge의 기술 블로그로 분리하면서 이 앱의 게시판 표를 지운다(ADR-009).
-- Tables: posts, post_tags, comments, post_like, comment_like (모두 삭제)
-- Compatibility: 게시판 데이터는 버린다. 기술 블로그 앱과 같은 DB를 쓰면 그 앱의 데이터가 지워지므로 DB를 나눈다.
-- Rollback: V0000의 게시판 표 정의로 다시 만든다. 지운 데이터는 돌아오지 않는다.
-- Verification: 빈 DB에 V0000~V0002를 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

DROP TABLE public.comment_like, public.post_like, public.post_tags, public.comments, public.posts;
```

`study/src/test/resources/db/testdata/afterMigrate.sql`의 첫 줄 주석:

```sql
-- 테스트 전용 Flyway 콜백. 학습 표는 accounts를 외래 키로 가리키므로, 테스트가 쓰는 계정 id 1~1000을 미리 넣는다.
```

`scripts/local-demo-seed.sql` 전체:

```sql
-- 로컬 데모 시드 — 학습 화면(/)에 로그인해 보기 위한 계정.
-- 사용법:  docker exec -i postforge-db sh -c 'psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < scripts/local-demo-seed.sql
-- 계정:    demouser / Demo1234  (USER + ADMIN — 관리자 API까지 확인 가능)
-- 재실행 안전: ON CONFLICT DO NOTHING. prod에는 절대 넣지 말 것.

INSERT INTO accounts (id, created_at, version, provider, status, nickname, username, email, password)
VALUES (100, now(), 0, 'LOCAL', 'ACTIVE', '데모유저', 'demouser', 'demo@test.local',
        '{bcrypt}$2a$10$s0jfEF7P0Uuhxa.B0JjyvuohsfZ5GdXWqbjcTDeZ5lkppwYAQ3qve')
ON CONFLICT (id) DO NOTHING;
INSERT INTO account_roles (account_id, role) VALUES (100,'USER'), (100,'ADMIN')
ON CONFLICT DO NOTHING;

-- 시퀀스를 시드 id 위로 올려 신규 가입과 충돌 방지
SELECT setval('accounts_id_seq', GREATEST((SELECT COALESCE(MAX(id),1) FROM accounts), 200));
```

- [ ] **Step 8: 테스트를 돌린다**

Run: `./gradlew test`
Expected: PASS. `ModuleBoundaryTest`가 통과하고, `:board` 프로젝트는 더 이상 없다.

- [ ] **Step 9: 게시판이 사라진 것에 맞춰 문서를 고친다**

`README.md`
- 12번째 줄의 `` (`/study.html`) ``를 `` (`/`) ``로 바꾼다.
- 14번째 줄(게시판 행)을 지운다.
- 18번째 줄 끝에 문장 하나를 붙인다: ` 게시판(게시글·댓글·좋아요·조회수)은 \`release/postforge\`의 기술 블로그로 옮겼습니다(ADR-009).`
- `7개 Gradle 모듈로`를 `6개 Gradle 모듈로`로 바꾼다.
- `` - `auth`, `board`, `ai`, `study`: 기능별 소유권 ``을 `` - `auth`, `ai`, `study`: 기능별 소유권 ``으로 바꾼다.
- `` 계정·게시글은 `scripts/local-demo-seed.sql`로 다시 넣습니다. ``를 `` 데모 계정은 `scripts/local-demo-seed.sql`로 다시 넣습니다. ``로 바꾼다.
- `` 데모 계정과 게시글은 `scripts/local-demo-seed.sql`로 넣습니다. ``를 `` 데모 계정은 `scripts/local-demo-seed.sql`로 넣습니다. ``로 바꾼다.

`CLAUDE.md`
- 둘째 문단의 `게시판과 로그인은 유지한다.`를 `게시판은 \`release/postforge\`의 기술 블로그로 옮겼고 이 앱에서는 지웠다([ADR-009](docs/decisions/adr-009-simplify-learning-flow.md)). 로그인은 유지한다.`로 바꾼다.
- 모듈 표에서 `board` 행을 지운다.
- `study` 행의 `` (`/study.html`) ``를 `` (`/`) ``로 바꾼다.

`docs/policy.md`
- 5번째 줄:
  ```markdown
  현재 PostForge는 사용자가 올린 자료로 학습하는 서비스다([ADR-008](./decisions/adr-008-switch-to-learning-platform.md), [ADR-009](./decisions/adr-009-simplify-learning-flow.md)). 로그인은 유지하고, 뉴스 수집·자동 게시·데일리 종합과 게시판은 지웠다.
  ```
- `## Access`부터 `## Account` 바로 앞까지:

```markdown
## Access

> Current: 회원 본인의 학습 자료, 관리자 권한 부여.
> Target: 회원 탈퇴 API.

PostForge 접근 정책은 회원의 학습과 운영자의 관리 작업을 구분한다.
권한 판단은 닉네임이나 로그인 `username`이 아니라 인증된 `account_id`를 기준으로 한다.

### Current Invariants

- 권한과 소유권은 인증된 `account_id`로 판단한다.

### Guest

- 회원가입과 로그인을 할 수 있다.
- 학습 기능은 사용할 수 없다.

### Member

- 본인 계정을 조회하고 닉네임·비밀번호를 변경할 수 있다.
- 본인 자료로 학습 기능(`/api/study/**`)을 쓸 수 있다. 다른 회원의 자료·문제는 볼 수 없다.

### Admin

- 다른 활성 계정에 ADMIN 권한을 줄 수 있다. 본인 승격은 하지 않는다.
- 일반 회원의 개인정보를 변경하는 권한은 이 정책에 포함하지 않는다.

### Write Boundary

- AI 기능은 인증된 Member/Admin의 명시적 요청에서만 실행한다.

### Target

- 회원 탈퇴 권한은 [Account](#target-withdrawal-and-retention)의 target policy를 따른다.

```

- Account 절의 네 문장을 고친다.
  - `` 프로필 응답 필드 집합의 정본은 [API 명세 Auth](./api/README.md#auth)의 `AccountResponse`와 [Board](./api/README.md#board)의 `ProfileResponse`다. ``를 `` 프로필 응답 필드 집합의 정본은 [API 명세 Auth](./api/README.md#auth)의 `AccountResponse`다. ``로 바꾼다.
  - `닉네임 변경은 이후 계정·프로필 응답과 새로 쓰는 게시글·댓글에 반영한다. 토큰에는 닉네임이 없다.`를 `닉네임 변경은 이후 계정 응답에 반영한다. 토큰에는 닉네임이 없다.`로 바꾼다.
  - `- 기존 게시글과 댓글에 저장된 작성자 닉네임 스냅샷은 변경하지 않는다.` 줄을 지운다.
  - `탈퇴 계정은 로그인, 토큰 재발급, 프로필 조회, 게시글/댓글 작성, 좋아요 변경을 할 수 없다.`를 `탈퇴 계정은 로그인, 토큰 재발급, 계정 조회, 학습 기능을 쓸 수 없다.`로 바꾼다.
  - `- 탈퇴 후에도 기존 게시글과 댓글의 작성자 스냅샷은 보존한다.` 줄을 지운다.
- `## Delete`부터 `## AI Cost` 바로 앞까지:

```markdown
## Delete

> Current status: 계정 탈퇴는 `AccountStatus.DELETED` soft delete로 설계하지만 탈퇴 API는 아직 구현되지 않았다.

PostForge 삭제 정책은 일반 사용자에게 리소스를 더 이상 노출하지 않는 것을 기준으로 한다.

### Visibility

- 삭제된 리소스는 식별자를 재사용하지 않는다.
- 삭제된 리소스는 일반 사용자에게 존재하지 않는 리소스처럼 보인다(404).
- 운영 감사나 복구를 위한 내부 조회는 일반 사용자 API와 분리한다.
- soft delete로 전환하면 물리 삭제는 별도 보존 기간과 정리 작업으로 처리한다.

```

- AI Cost 절의 `- 게시글 목록·상세·댓글 조회는 AI를 호출하지 않는다.` 줄을 지운다.

`docs/architecture/flows.md`
- 3번째 줄 끝에 ` 게시판은 [ADR-009](../decisions/adr-009-simplify-learning-flow.md)에 따라 지웠다.`를 붙인다.
- `- Redis에는 인증 보호, token, 좋아요 보호, 조회수처럼 복구 가능한 보조 상태만 둔다.`를 `- Redis에는 인증 보호와 token처럼 복구 가능한 보조 상태만 둔다.`로 바꾼다.
- `## Board` 절 전체(제목부터 `## Study` 바로 앞까지)를 지운다.

`docs/architecture/module-dependencies.md`
- 허용 의존성 표에서 `app` 행을 `` | `app` | `core`, `support`, `auth`, `ai`, `study` | ``로 바꾸고 `board` 행을 지운다.
- 역방향 의존 목록에서 `` - `board` → `auth` `` 줄을 지운다.
- 31번째 줄 문단:
  ```markdown
  모듈 안에서는 `domain`이 `presentation`·`infrastructure`에, `application`이 `presentation`에 의존하지 않는다. 예외는 없다. 응답으로 그대로 나가는 조회 결과(study의 `SourceDetail` 등)는 `application` record로 두고 컨트롤러가 그대로 반환한다. 필드가 같은 Response를 하나 더 만들어 옮겨 담지 않는다. 예외는 모듈 간 계약이다. `core`의 record를 HTTP 응답으로 그대로 내보내지 않아, 계약을 바꿀 때 API가 함께 바뀌지 않게 한다.
  ```
- 33번째 줄 문단:
  ```markdown
  JPA 저장소(Spring Data repository)는 `domain`에 두고 `application` 서비스가 직접 쓴다. 저장소를 1:1로 감싸기만 하는 Store 인터페이스와 어댑터는 만들지 않는다. Store 인터페이스(`application`)와 구현(`infrastructure`)은 Redis처럼 JPA가 아닌 저장소를 감쌀 때만 나눈다.
  ```
- 코드 배치 기준 표의 `` `auth`, `board`, `ai`, `study` ``를 `` `auth`, `ai`, `study` ``로 바꾼다.
- `` 기능 모듈 내부의 `auth.support.error`, `board.support.error` 같은 패키지는 ``를 `` 기능 모듈 내부의 `auth.support.error`, `study.support.error` 같은 패키지는 ``로 바꾼다.
- 모듈 책임 표에서 `board` 행을 지운다.
- 비자명한 선언 표에서 `` `core`의 `spring-data-commons`는 `api` `` 행을 지운다.
- 주요 연결 경계 표에서 `` `board` ↔ 인증 `` 행을 지운다.

`docs/architecture/redis-cache-strategy.md` 전체:

```markdown
# Redis 사용 범위

Redis에는 인증 보호와 token처럼 잃어도 복구할 수 있는 보조 상태만 둔다. key 이름과 소유 모듈은 [DB Schema Ownership](../database/schema-ownership.md#non-relational-storage)이 정본이고, 장애 시 처리는 [요청 흐름 Auth](./flows.md#auth)를 따른다.

| 용도 | 소유 |
| --- | --- |
| refresh token | `auth` |
| 이메일 인증 token·인증 완료 표시·발송 제한 | `auth` |
| 로그인 시도 제한 | `auth` |
| OAuth2 일회성 교환 code | `auth` |

게시판의 조회수 버퍼와 좋아요 보호는 게시판과 함께 `release/postforge`의 기술 블로그로 옮겼다([ADR-009](../decisions/adr-009-simplify-learning-flow.md)). 조회수 버퍼를 고른 이유는 [ADR-001](../decisions/adr-001-use-redis-for-view-count.md)에 남아 있다.
```

`docs/database/schema-ownership.md`
- Relational Tables 표에서 `board` 행 다섯 개를 지운다.
- Non-Relational Storage 표에서 `board` 행 두 개를 지운다.
- 마이그레이션 규칙 둘째 문단의 `` `V0001`은 단순 흐름에 없는 학습 표·열을 지웠다(2026-10-19, ADR-009). `` 뒤에 `` `V0002`는 게시판 표를 지웠다(2026-10-19, ADR-009). ``를 붙인다.
- 셋째 문단의 `게시판·학습 테스트는 계정 외래 키 때문에`를 `학습 테스트는 계정 외래 키 때문에`로 바꾼다.

`docs/database/postforge-mvp-erd.md` 전체:

````markdown
# PostForge MVP ERD

> Current status: 현재 구현을 시각화한 derived document다.
> Table ownership의 기준은 [DB Schema Ownership](./schema-ownership.md)이고, 물리 schema의 기준은 `app/src/main/resources/db/migration/`의 Flyway SQL이다.

이 문서는 계정 표의 관계와 컬럼을 ERD 관점으로 보여준다. 학습(`study_*`) 표는 [DB Schema Ownership](./schema-ownership.md)에 있다. 게시판 표는 2026-10-19에 지웠다([ADR-009](../decisions/adr-009-simplify-learning-flow.md)).

## ERD

```mermaid
erDiagram
    ACCOUNTS ||--o{ ACCOUNT_ROLES : has

    ACCOUNTS {
        bigint id PK
        varchar username UK
        varchar password
        varchar email UK
        varchar nickname UK
        varchar provider
        varchar provider_id
        bigint version
        varchar status
        timestamp created_at
        timestamp updated_at
    }

    ACCOUNT_ROLES {
        bigint account_id FK
        varchar role
    }
```
````

`docs/api/README.md`
- 5번째 줄:
  ```markdown
  제품은 사용자가 올린 자료로 학습하는 서비스다([ADR-008](../decisions/adr-008-switch-to-learning-platform.md), [ADR-009](../decisions/adr-009-simplify-learning-flow.md)). 학습 API는 [Study](#study), 화면은 `/`다. 뉴스 수집·자동 게시·데일리 종합 API와 게시판 API는 지웠다.
  ```
- `### 페이지 조회 계약` 절과 `### Success` 절(`PageResponse` 표)을 통째로 지운다.
- `429` 행의 `이메일·로그인·좋아요 요청 보호 한도 초과`를 `이메일·로그인 요청 보호 한도 초과`로 바꾼다.
- `RegisterRequest.nickname` 행의 `게시글·댓글에 노출할 고유 표시명`을 `화면에 보일 고유 표시명`으로 바꾼다.
- `<a id="board"></a>` 줄부터 `<a id="study"></a>` 바로 앞까지(Board 절 전체)를 지운다.

`docs/performance/README.md`의 `보관된 측정은 주로 게시판·인증 API를 대상으로 한다. …` 문단 바로 뒤에 한 문단을 넣는다.

```markdown
게시판은 2026-10-19 이 앱에서 지우고 `release/postforge`의 기술 블로그로 옮겼다([ADR-009](../decisions/adr-009-simplify-learning-flow.md)). 아래 게시판 측정은 그 브랜치의 코드 기준이다.
```

- [ ] **Step 10: 남은 게시판 흔적이 없는지 찾는다**

```bash
grep -rnE '/api/posts|study\.html|board' --include='*.java' --include='*.md' --include='*.yml' --include='*.gradle' --include='*.html' --include='*.js' --include='*.sql' . \
  | grep -vE '/build/|docs/decisions/adr-00[1-8]|docs/performance/|docs/superpowers/|V0000__|V0002__|dashboard|대시보드'
```

Expected: 아무것도 나오지 않는다. 나오면 그 줄을 이 Task의 기준에 맞춰 고친다. ADR-001~008, 성능 보관 문서, 설계·계획 문서, V0000은 당시 기록이라 그대로 둔다.

- [ ] **Step 11: 전체 테스트를 다시 돌리고 커밋한다**

Run: `./gradlew test`
Expected: PASS

```bash
git add -A
git commit -F - <<'EOF'
refactor(board): 게시판을 학습 앱에서 제거

- board 모듈, 게시판만 쓰던 core 프로필 포트·PageResponse, auth 어댑터 삭제
- 스케줄링 설정과 app 보안·OpenAPI의 게시판 경로 삭제
- V0002로 게시판 표 삭제
- 학습 화면을 index.html로 옮기고 게시판 화면 삭제
- 데모 시드에서 게시글 삭제
- 정책·흐름·모듈·스키마·ERD·API·Redis 문서에서 게시판 삭제
EOF
```
