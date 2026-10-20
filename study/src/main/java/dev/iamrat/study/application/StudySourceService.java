package dev.iamrat.study.application;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import dev.iamrat.study.domain.ExcerptPicker;
import dev.iamrat.study.domain.QuestionDraftRules;
import dev.iamrat.study.domain.StudyQuestion;
import dev.iamrat.study.domain.StudyQuestionRepository;
import dev.iamrat.study.domain.StudySource;
import dev.iamrat.study.domain.StudySourceRepository;
import dev.iamrat.study.domain.StudySourceRepository.Header;
import dev.iamrat.study.domain.StudyUpload;
import dev.iamrat.study.domain.StudyUploadRepository;
import dev.iamrat.study.infrastructure.extract.ExtractedText;
import dev.iamrat.study.infrastructure.extract.UploadedFileReader;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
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
    static final int DAILY_UPLOAD_LIMIT = 20;
    private static final int NOTES_MAX = 1000;
    private static final int TITLE_MAX = 100;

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

    private final StudySourceRepository sourceRepository;
    private final StudyQuestionRepository questionRepository;
    private final StudyUploadRepository uploadRepository;
    private final StudyAssistant studyAssistant;
    private final UploadedFileReader fileReader;
    private final TransactionTemplate transactionTemplate;
    private final Executor executor;
    private final Clock clock;
    // LLM 읽기 제한 시간(기본 60초)은 요청마다 센다. 동시에 보내면 LLM 서버 앞에서 기다린 시간까지 그 안에 들어가 뒤 요청이 끊긴다.
    // ponytail: 서버 전체에서 LLM 호출 하나. 생성이 45초 안팎이라 연달아 올리면 뒤 문서는 앞 생성이 끝날 때까지 기다린다.
    // LLM 서버가 여럿을 함께 받을 수 있으면 허용 수를 늘린다.
    private final Semaphore llmSlot = new Semaphore(1);

    public StudySourceService(
        StudySourceRepository sourceRepository,
        StudyQuestionRepository questionRepository,
        StudyUploadRepository uploadRepository,
        StudyAssistant studyAssistant,
        UploadedFileReader fileReader,
        TransactionTemplate transactionTemplate,
        @Qualifier("applicationTaskExecutor") Executor executor,
        Clock clock
    ) {
        this.sourceRepository = sourceRepository;
        this.questionRepository = questionRepository;
        this.uploadRepository = uploadRepository;
        this.studyAssistant = studyAssistant;
        this.fileReader = fileReader;
        this.transactionTemplate = transactionTemplate;
        this.executor = executor;
        this.clock = clock;
    }

    public Long create(Long ownerAccountId, String title, String content) {
        return create(ownerAccountId, title, content, List.of());
    }

    /** 하루 상한을 먼저 본 뒤 파일을 읽는다. 상한을 넘은 요청이 변환 프로세스를 띄우지 않게 한다. */
    public Long createFromFile(Long ownerAccountId, String title, String filename, byte[] bytes) {
        ensureUploadAllowed(ownerAccountId);
        ExtractedText extracted = fileReader.read(filename, bytes);
        if (extracted.text().isBlank()) {
            throw new CustomException(StudyErrorCode.NO_TEXT_FOUND);
        }
        return create(ownerAccountId, titleOf(title, filename), extracted.text(), extracted.notes());
    }

    // 제목을 비우면 파일 이름에서 경로와 확장자를 뗀 것을 쓴다.
    private static String titleOf(String title, String filename) {
        String chosen = title != null && !title.isBlank() ? title.strip()
            : filename == null ? "" : filename.replaceAll(".*[/\\\\]", "").replaceAll("\\.[^.]+$", "").strip();
        if (chosen.isEmpty()) {
            chosen = "올린 문서";
        }
        return chosen.length() <= TITLE_MAX ? chosen : chosen.substring(0, TITLE_MAX);
    }

    /**
     * 자료 저장은 바로 커밋하고, 느린 LLM 질문 생성은 뒤로 넘긴다.
     * 이 메서드에 트랜잭션을 걸면 생성 작업이 커밋 전 데이터를 못 볼 수 있다.
     * 업로드 기록은 자료와 한 트랜잭션으로 남긴다.
     */
    Long create(Long ownerAccountId, String title, String content, List<String> notes) {
        ensureUploadAllowed(ownerAccountId);
        LocalDateTime now = now();
        // PostgreSQL은 글자 열에 NUL(U+0000)을 받지 않아 저장이 무결성 오류로 끝난다. 붙여넣기와 PDF의 매핑 없는 글자에서 온다.
        StudySource source = StudySource.create(ownerAccountId, title.replace("\u0000", ""), content.replace("\u0000", ""),
            joinNotes(notes), now);
        transactionTemplate.executeWithoutResult(status -> {
            sourceRepository.save(source);
            uploadRepository.save(StudyUpload.create(ownerAccountId, now));
        });
        submit(source);
        return source.getId();
    }

    /**
     * 계정마다 하루 20개까지 올린다. 올릴 때마다 LLM을 한 번 부르므로, 가입만 하면 끝없이 돌릴 수 있는 것을 막는다.
     * 문서를 지워도 줄지 않게, 문서가 아니라 지워도 남는 업로드 기록(StudyUpload)을 센다.
     * ponytail: 세는 시점과 저장하는 시점 사이 경합으로 몇 개 넘을 수 있다. 정확해야 하면 계정 행 잠금이나 원자 카운터로 바꾼다.
     * ponytail: 기록은 계정마다 하루 20행 이내로 쌓인다. 쌓인 양이 문제가 되면 하루보다 오래된 행을 지운다.
     */
    void ensureUploadAllowed(Long ownerAccountId) {
        LocalDateTime startOfToday = now().toLocalDate().atStartOfDay();
        if (uploadRepository.countByOwnerAccountIdAndCreatedAtGreaterThanEqual(ownerAccountId, startOfToday)
            >= DAILY_UPLOAD_LIMIT) {
            throw new CustomException(StudyErrorCode.DAILY_UPLOAD_LIMIT);
        }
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
        try {
            executor.execute(() -> {
                try {
                    generateQuestions(source);
                } catch (RuntimeException e) {
                    log.error("study question generation failed. sourceId={}", source.getId(), e);
                }
            });
        } catch (RejectedExecutionException e) {
            // 종료 중이라 실행기가 닫혔다. 자료는 이미 저장돼 GENERATING으로 남고, 다음 기동이 다시 맡는다.
            log.info("study question generation left for next start. sourceId={}", source.getId());
        }
    }

    @Transactional(readOnly = true)
    public List<SourceSummary> list(Long ownerAccountId) {
        List<Header> owned = sourceRepository.findHeadersByOwnerAccountIdOrderByIdDesc(ownerAccountId);
        Map<Long, long[]> counts = new HashMap<>();
        if (!owned.isEmpty()) {
            for (Object[] row : questionRepository.countsBySource(owned.stream().map(Header::getId).toList())) {
                counts.put((Long) row[0], new long[] {(Long) row[1], (Long) row[2], (Long) row[3]});
            }
        }
        return owned.stream().map(header -> {
            long[] count = counts.getOrDefault(header.getId(), new long[3]);
            return new SourceSummary(header.getId(), header.getTitle(), header.getQuestionStatus().name(),
                (int) count[0], (int) count[1], (int) count[2], header.getCreatedAt());
        }).toList();
    }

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

    /** 문제는 외래 키(ON DELETE CASCADE)가 함께 지운다. 남의 문서는 404다. */
    @Transactional
    public void delete(Long ownerAccountId, Long sourceId) {
        sourceRepository.delete(sourceRepository.getOwned(sourceId, ownerAccountId));
    }

    /**
     * LLM 호출은 트랜잭션 밖에서 하고, 결과 저장만 짧은 트랜잭션으로 묶는다.
     * 종료 중인 실행기는 일하는 스레드를 인터럽트한다. 그때는 저장하지 않아 자료가 GENERATING으로 남고, 다음 기동이 다시 맡는다.
     */
    private void generateQuestions(StudySource source) {
        String content = source.getContent();
        String excerpt = ExcerptPicker.pick(content);
        try {
            llmSlot.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        List<QuestionDraft> drafts;
        try {
            drafts = studyAssistant.draftQuestions(excerpt, QUESTION_LIMIT);
        } finally {
            llmSlot.release();
        }
        // 끊긴 LLM 호출은 빈 응답으로 돌아온다. 저장하면 "AI가 응답하지 않았어요"인 READY로 굳어 다시 맡지 않는다.
        if (Thread.currentThread().isInterrupted()) {
            return;
        }
        List<QuestionDraft> usable = drafts.stream().flatMap(draft -> QuestionDraftRules.keep(content, draft).stream()).toList();
        LocalDateTime now = now();

        transactionTemplate.executeWithoutResult(status -> {
            // 원래 작업과 기동 직후 복구가 같은 자료를 함께 맡을 수 있다. 동시에 돌면 @Version이, 차례로 돌면 이 검사가 두 번째 저장을 막는다.
            // 생성 중에 지워진 자료는 저장할 곳이 없으니 조용히 끝낸다.
            StudySource managed = sourceRepository.findById(source.getId()).orElse(null);
            if (managed == null || managed.getQuestionStatus() != StudySource.QuestionStatus.GENERATING) {
                return;
            }
            usable.stream().limit(QUESTION_LIMIT).forEach(draft -> questionRepository.save(
                StudyQuestion.create(source, draft.question(), draft.answer(), draft.evidence(), now)));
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

    private static String joinNotes(List<String> notes) {
        if (notes.isEmpty()) {
            return null;
        }
        String joined = String.join("\n", notes);
        return joined.length() <= NOTES_MAX ? joined : joined.substring(0, NOTES_MAX);
    }

    private static List<String> notesOf(StudySource source) {
        String notes = source.getExtractionNotes();
        return notes == null ? List.of() : List.of(notes.split("\n"));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
