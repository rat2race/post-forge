package dev.iamrat.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import dev.iamrat.study.application.StudyPracticeService.AnswerResult;
import dev.iamrat.study.application.StudySourceService.QuestionView;
import dev.iamrat.study.application.StudySourceService.SourceDetail;
import dev.iamrat.study.application.StudySourceService.SourceSummary;
import dev.iamrat.study.domain.StudyQuestion;
import dev.iamrat.study.domain.StudyQuestionRepository;
import dev.iamrat.study.domain.StudySource;
import dev.iamrat.study.domain.StudySourceRepository;
import dev.iamrat.study.domain.StudyUploadRepository;
import dev.iamrat.study.infrastructure.extract.UploadedFileReader;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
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
    @Autowired private StudyPracticeService practice;
    @Autowired private FakeStudyAssistant assistant;
    @Autowired private MutableClock clock;
    @Autowired private StudySourceRepository sourceRepository;
    @Autowired private StudyQuestionRepository questionRepository;
    @Autowired private StudyUploadRepository uploadRepository;
    @Autowired private UploadedFileReader fileReader;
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
            new QuestionDraft("READ COMMITTED는 어떤 데이터를 읽나요?", "커밋된 데이터", "커밋된 데이터만 읽는다"),
            new QuestionDraft("팬텀 리드는 왜 생기나요?", "범위 잠금", "범위 잠금이 없어서 팬텀 리드가 생긴다")
        );

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.questionStatus()).isEqualTo("READY");
        assertThat(detail.discardedQuestionCount()).isEqualTo(1);
        assertThat(detail.questions()).extracting(QuestionView::question)
            .containsExactly("READ COMMITTED는 어떤 데이터를 읽나요?");
        assertThat(questionRepository.findBySourceIdOrderById(sourceId))
            .extracting(StudyQuestion::getAnswer).containsExactly("커밋된 데이터");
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
        assistant.drafts = List.of(new QuestionDraft("가".repeat(501), "커밋된 데이터", "커밋된 데이터만 읽는다"));

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.draftedQuestionCount()).isEqualTo(1);
        assertThat(detail.discardedQuestionCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("문제에 정답이 보이는 초안은 빈칸 문제로 바꿔 저장하고 버린 수에 넣지 않는다")
    void savesClozeInsteadOfQuestionThatShowsAnswer() {
        assistant.drafts = List.of(new QuestionDraft("커밋된 데이터는 무엇인가요?", "커밋된 데이터", "커밋된 데이터만 읽는다"));

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.discardedQuestionCount()).isZero();
        assertThat(detail.questions()).extracting(QuestionView::question).containsExactly("____만 읽는다");
    }

    @Test
    @DisplayName("LLM 초안을 모두 버려서 0개가 되면 이유에 버린 수가 나온다")
    void emptyReasonMentionsDiscardedDrafts() {
        assistant.drafts = List.of(
            new QuestionDraft("지어낸 문제", "없는 말", "자료에 없는 문장입니다"),
            new QuestionDraft("또 지어낸 문제", "없는 말", "이것도 자료에 없는 문장")
        );

        Long sourceId = sources.create(me, "메모", "짧은 메모");

        assertThat(sources.get(me, sourceId).emptyReason()).isEqualTo("AI가 낸 문제 2개가 문서와 맞지 않아 모두 뺐어요.");
    }

    @Test
    @DisplayName("문제가 하나라도 있으면 0개 사유는 비어 있다")
    void noEmptyReasonWhenQuestionsExist() {
        assistant.drafts = List.of(new QuestionDraft("무엇을 읽나요?", "커밋된 데이터", "커밋된 데이터만 읽는다"));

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
            new QuestionDraft("무엇을 읽나요?", "커밋된 데이터", "커밋된 데이터만 읽는다"),
            new QuestionDraft("문장마다 무엇을 새로 쓰나요?", "스냅샷", "문장마다 새 스냅샷을 쓴다"),
            new QuestionDraft("지어낸 문제", "없는 말", "자료에 없는 문장입니다")
        );

        Long sourceId = sources.create(me, "격리 수준", CONTENT);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.draftedQuestionCount()).isEqualTo(3);
        assertThat(detail.discardedQuestionCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("긴 자료는 4000자 안으로 골라서 LLM에 보내고, 근거 검증은 원문 전체로 한다")
    void longSourceSendsPickedTextButVerifiesAgainstWholeContent() {
        String tail = "맨 끝 문단의 핵심 문장은 여기에 있다.";
        String content = "앞부분 문장이 길게 이어진다.\n".repeat(600) + tail + "\n";
        assistant.drafts = List.of(new QuestionDraft("맨 끝 문단의 핵심 문장은 어디에 있나요?", "여기", tail));

        Long sourceId = sources.create(me, "긴 자료", content);

        assertThat(assistant.lastContent).hasSizeLessThanOrEqualTo(4_000).doesNotContain(tail);
        assertThat(questionRepository.findBySourceIdOrderById(sourceId))
            .extracting(StudyQuestion::getAnswer).containsExactly("여기");
    }

    @Test
    @DisplayName("쓸 수 있는 초안이 8개를 넘어도 문제는 8개만 저장한다")
    void savesAtMostEightQuestions() {
        String content = IntStream.rangeClosed(1, 9)
            .mapToObj(i -> "항목 " + i + "번의 정답 용어는 용어" + i + "이다.")
            .collect(Collectors.joining("\n"));
        assistant.drafts = IntStream.rangeClosed(1, 9)
            .mapToObj(i -> new QuestionDraft("항목 " + i + "번의 정답 용어는?", "용어" + i, "항목 " + i + "번의 정답 용어는 용어" + i + "이다."))
            .toList();

        Long sourceId = sources.create(me, "아홉 항목", content);

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.questions()).hasSize(8);
        assertThat(detail.draftedQuestionCount()).isEqualTo(9);
        assertThat(detail.discardedQuestionCount()).isZero();
    }

    @Test
    @DisplayName("재시작으로 생성이 끊겨 GENERATING에 머문 자료는 기동 직후 다시 생성한다")
    void resumesStuckGenerationWhenApplicationIsReady() {
        assistant.drafts = List.of(new QuestionDraft("무엇을 읽나요?", "커밋된 데이터", "커밋된 데이터만 읽는다"));
        Long sourceId = sourceRepository.save(StudySource.create(me, "끊긴 자료", CONTENT, null, NOW)).getId();
        assertThat(sources.get(me, sourceId).questionStatus()).isEqualTo("GENERATING");

        context.publishEvent(new ApplicationReadyEvent(new SpringApplication(), new String[0], context, Duration.ZERO));

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.questionStatus()).isEqualTo("READY");
        assertThat(detail.questions()).extracting(QuestionView::question).containsExactly("무엇을 읽나요?");
    }

    @Test
    @DisplayName("같은 자료의 생성이 두 번 맡겨져 차례로 돌아도(원래 작업과 기동 직후 복구) 문제는 한 번만 저장된다")
    void duplicateGenerationJobsSaveQuestionsOnce() {
        assistant.drafts = List.of(new QuestionDraft("무엇을 읽나요?", "커밋된 데이터", "커밋된 데이터만 읽는다"));
        List<Runnable> queued = new ArrayList<>();
        StudySourceService queuedSources = newQueuedService(queued);
        Long sourceId = queuedSources.create(me, "격리 수준", CONTENT);
        queuedSources.resumeGenerating();

        queued.forEach(Runnable::run);

        assertThat(sources.get(me, sourceId).questions()).extracting(QuestionView::question)
            .containsExactly("무엇을 읽나요?");
    }

    @Test
    @DisplayName("종료 중 끊긴 생성은 저장하지 않고 GENERATING으로 남겨 다음 기동에 넘긴다")
    void interruptedGenerationStaysGenerating() {
        // 종료 중인 실행기는 일하는 스레드를 인터럽트하고, LLM 어댑터는 그때 빈 응답을 돌려준다.
        StudySourceService interrupted = newService((content, limit) -> {
            Thread.currentThread().interrupt();
            return List.of();
        }, Runnable::run);
        Long sourceId;
        try {
            sourceId = interrupted.create(me, "격리 수준", CONTENT);
        } finally {
            // 인터럽트 표시가 남으면 다음 DB 호출이 끊긴다.
            Thread.interrupted();
        }

        assertThat(sources.get(me, sourceId).questionStatus()).isEqualTo("GENERATING");
    }

    @Test
    @DisplayName("LLM 차례를 기다리다 끊긴 생성은 LLM을 부르지 않고 GENERATING으로 남는다")
    void generationInterruptedWhileWaitingSkipsLlm() {
        int before = assistant.calls;
        StudySourceService interrupted = newService(assistant, task -> {
            Thread.currentThread().interrupt();
            try {
                task.run();
            } finally {
                Thread.interrupted();
            }
        });

        Long sourceId = interrupted.create(me, "격리 수준", CONTENT);

        assertThat(assistant.calls).isEqualTo(before);
        assertThat(sources.get(me, sourceId).questionStatus()).isEqualTo("GENERATING");
    }

    @Test
    @DisplayName("실행기가 닫혀 생성을 맡기지 못해도 업로드는 성공하고 자료는 GENERATING으로 남는다")
    void uploadSucceedsWhenExecutorIsClosed() {
        StudySourceService closing = newService(assistant, task -> {
            throw new RejectedExecutionException("closed");
        });

        Long sourceId = closing.create(me, "격리 수준", CONTENT);

        assertThat(sources.get(me, sourceId).questionStatus()).isEqualTo("GENERATING");
    }

    @Test
    @DisplayName("LLM 호출은 한 번에 하나씩 해서, 뒤 생성이 기다리는 동안 읽기 제한 시간을 쓰지 않는다")
    void llmCallsRunOneAtATime() throws Exception {
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger maxInFlight = new AtomicInteger();
        List<Runnable> queued = new ArrayList<>();
        StudySourceService queuedSources = newService((content, limit) -> {
            maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                inFlight.decrementAndGet();
            }
            return List.of();
        }, queued::add);
        queuedSources.create(me, "1장", CONTENT);
        queuedSources.create(me, "2장", CONTENT);

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Object>> runs = queued.stream().map(job -> pool.submit(() -> {
                start.await();
                job.run();
                return null;
            })).toList();
            start.countDown();
            for (Future<Object> run : runs) {
                run.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(maxInFlight).hasValue(1);
    }

    @Test
    @DisplayName("계정마다 하루 20개까지 올릴 수 있고, 다음 날 다시 올릴 수 있다")
    void dailyUploadLimitResetsNextDay() {
        for (int i = 0; i < 20; i++) {
            sources.create(me, "자료 " + i, CONTENT);
        }

        assertThatThrownBy(() -> sources.create(me, "21번째", CONTENT))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.DAILY_UPLOAD_LIMIT);

        clock.advance(Duration.ofDays(1));
        assertThat(sources.create(me, "다음 날", CONTENT)).isNotNull();
    }

    @Test
    @DisplayName("지운 문서도 오늘 올린 수에 세어, 지운 뒤에도 21번째는 받지 않는다")
    void deletedDocumentStillCountsTowardDailyLimit() {
        Long first = sources.create(me, "자료 0", CONTENT);
        for (int i = 1; i < 20; i++) {
            sources.create(me, "자료 " + i, CONTENT);
        }
        sources.delete(me, first);

        assertThatThrownBy(() -> sources.create(me, "21번째", CONTENT))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.DAILY_UPLOAD_LIMIT);
    }

    @Test
    @DisplayName("60만 자를 넘는 자료는 받지 않는다")
    void rejectsTooLongContent() {
        assertThatThrownBy(() -> sources.create(me, "긴 자료", "가".repeat(600_001)))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TEXT_TOO_LONG);
    }

    @Test
    @DisplayName("글자에 섞인 NUL 문자는 지우고 저장한다")
    void stripsNulCharacters() {
        Long sourceId = sources.create(me, "격리\u0000 수준", "커밋된\u0000 데이터만 읽는다");

        StudySource saved = sourceRepository.findById(sourceId).orElseThrow();
        assertThat(saved.getTitle()).isEqualTo("격리 수준");
        assertThat(saved.getContent()).isEqualTo("커밋된 데이터만 읽는다");
    }

    @Test
    @DisplayName("변환하며 놓친 것은 줄마다 나뉘어 상세에 나온다")
    void extractionNotesAppearInDetail() {
        Long sourceId = sources.create(me, "변환 자료", CONTENT, List.of("그림 2개는 빠졌어요", "표 1개는 줄글로 풀렸어요"));

        assertThat(sources.get(me, sourceId).extractionNotes())
            .containsExactly("그림 2개는 빠졌어요", "표 1개는 줄글로 풀렸어요");
    }

    @Test
    @DisplayName("파일을 올리면 뽑은 글자로 문서를 만들고, 제목을 비우면 파일 이름을 쓴다")
    void createsDocumentFromFile() {
        Long sourceId = sources.createFromFile(me, " ", "C:\\notes\\격리 수준.md",
            CONTENT.getBytes(StandardCharsets.UTF_8));

        SourceDetail detail = sources.get(me, sourceId);
        assertThat(detail.title()).isEqualTo("격리 수준");
        assertThat(sourceRepository.findById(sourceId).orElseThrow().getContent()).contains("커밋된 데이터만 읽는다");
    }

    @Test
    @DisplayName("글자가 하나도 없는 파일은 문서로 만들지 않는다")
    void rejectsFileWithoutText() {
        assertThatThrownBy(() -> sources.createFromFile(me, null, "empty.txt", "  \n ".getBytes(StandardCharsets.UTF_8)))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.NO_TEXT_FOUND);
    }

    @Test
    @DisplayName("하루 상한을 넘으면 파일을 읽기 전에 거절한다")
    void dailyLimitIsCheckedBeforeReadingFile() {
        for (int i = 0; i < 20; i++) {
            sources.create(me, "자료 " + i, CONTENT);
        }

        assertThatThrownBy(() -> sources.createFromFile(me, null, "unknown.bin", new byte[] {1, 2, 3}))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.DAILY_UPLOAD_LIMIT);
    }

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
        assertThat(afterRight.questionCount()).isEqualTo(2);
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
    @DisplayName("히스토리·상세·삭제는 LLM을 부르지 않는다")
    void historyDetailAndDeleteNeverCallLlm() {
        assistant.drafts = List.of(COMMITTED);
        Long sourceId = sources.create(me, "격리 수준", CONTENT);
        int before = assistant.calls;

        sources.list(me);
        sources.get(me, sourceId);
        sources.delete(me, sourceId);

        assertThat(assistant.calls).isEqualTo(before);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    @DisplayName("생성 중에 문서를 지우면 생성 작업은 오류 없이 끝나고 문제를 남기지 않는다")
    void deletingDuringGenerationEndsQuietly(CapturedOutput output) {
        assistant.drafts = List.of(COMMITTED);
        List<Runnable> queued = new ArrayList<>();
        StudySourceService queuedSources = newQueuedService(queued);
        Long sourceId = queuedSources.create(me, "격리 수준", CONTENT);

        sources.delete(me, sourceId);
        queued.forEach(Runnable::run);

        // 생성 작업의 예외는 submit이 로그로 삼키므로, 오류 로그가 없어야 조용히 끝난 것이다.
        assertThat(output.getAll()).doesNotContain("study question generation failed");
        assertThat(questionRepository.findBySourceIdOrderById(sourceId)).isEmpty();
    }

    private StudySourceService newQueuedService(List<Runnable> queued) {
        return newService(assistant, queued::add);
    }

    private StudySourceService newService(StudyAssistant studyAssistant, Executor executor) {
        return new StudySourceService(sourceRepository, questionRepository, uploadRepository, studyAssistant, fileReader,
            transactionTemplate, executor, clock);
    }
}
