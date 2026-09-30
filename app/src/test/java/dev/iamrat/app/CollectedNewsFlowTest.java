package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import dev.iamrat.ai.search.application.SearchPort;
import dev.iamrat.ai.support.application.TextGenerationClient;
import dev.iamrat.board.post.domain.Post;
import dev.iamrat.board.post.infrastructure.persistence.PostRepository;
import dev.iamrat.board.post.infrastructure.persistence.PostReferenceLinkRepository;
import dev.iamrat.board.view.application.ViewCountService;
import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.core.board.post.PostCategory;
import dev.iamrat.core.board.post.PostPublishOrigin;
import dev.iamrat.core.board.post.LaunchNewsPostDraft;
import dev.iamrat.ingest.document.application.DocumentIngestResult;
import dev.iamrat.ingest.document.application.IngestDocumentsUseCase;
import dev.iamrat.ingest.news.application.*;
import dev.iamrat.ingest.news.domain.NewsPublishJob;
import dev.iamrat.ingest.news.infrastructure.persistence.NewsJobRepository;
import dev.iamrat.source.news.application.NewsSourceClient;
import dev.iamrat.source.news.application.NewsSourceItem;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "spring.config.import=optional:classpath:application-monitoring.yml")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class CollectedNewsFlowTest {
    private static final Instant NOW = Instant.parse("2026-09-28T01:00:00Z");
    @Autowired NewsJobService jobs;
    @Autowired NewsJobRepository queue;
    @Autowired NewsArticleProcessor articles;
    @Autowired PublishLaunchNewsUseCase legacy;
    @Autowired PublishDailyDigestUseCase digest;
    @Autowired PostRepository posts;
    @Autowired PostReferenceLinkRepository references;
    @Autowired LaunchNewsPostRecorder recorder;
    @Autowired MockMvc mvc;
    @MockitoBean NewsSourceClient source;
    @MockitoBean IngestDocumentsUseCase vector;
    @MockitoBean TextGenerationClient model;
    @MockitoBean SearchPort search;
    @MockitoBean Clock clock;
    @MockitoBean ViewCountService viewCounts;

    @BeforeEach
    void resetData() {
        queue.deleteAll();
        references.deleteAll();
        posts.deleteAll();
        when(clock.instant()).thenReturn(NOW);
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        doReturn(new DocumentIngestResult(1, 1)).when(vector).ingest(any());
    }

    @Test
    void collectsDuplicatesOnceAndPublishesEveryDistinctArticleWithGeneratedCategory() {
        var input = List.of(
            item("새 컴퓨터 소식", "1"),
            item("할인 행사 소식", "2"),
            item("화장품 연구 결과", "3"),
            item("지역 교통 정책", "4"),
            item("같은 기사의 다른 검색 결과", "1?utm_source=naver"));
        when(source.search(any())).thenReturn(input);
        when(model.generateForPublishing(anyString(), anyString())).thenAnswer(call -> {
            String prompt = call.getArgument(1);
            String category = prompt.contains("새 컴퓨터") ? "DIGITAL"
                : prompt.contains("화장품") ? "BEAUTY" : "GENERAL";
            return json(category);
        });
        var scheduler = new LaunchNewsPublishScheduler(source, jobs, clock, List.of("기술"), 5);

        scheduler.collectNews();
        scheduler.collectNews();
        assertThat(queue.count()).isEqualTo(8);
        assertThat(posts.count()).isZero(); // Collection commits snapshots, not generated posts.
        runWorker(8);

        assertThat(posts.findAll()).hasSize(4).allMatch(post -> post.getCategory() == PostCategory.NEWS);
        assertThat(posts.findAll()).extracting(Post::getBoardCategory)
            .containsExactlyInAnyOrder(BoardCategory.DIGITAL, BoardCategory.BEAUTY,
                BoardCategory.GENERAL, BoardCategory.GENERAL);
        assertThat(references.count()).isEqualTo(4);
        assertThat(queue.findAll()).allMatch(job -> job.getStatus() == NewsPublishJob.Status.COMPLETED);
        verify(model, times(4)).generateForPublishing(anyString(), anyString());
        verify(vector, times(4)).ingest(any());
        verifyNoInteractions(search);

        scheduler.collectNews();
        runWorker(8);
        assertThat(posts.count()).isEqualTo(4);
        verify(model, times(4)).generateForPublishing(anyString(), anyString());
    }

    @Test
    void invalidCategoryAndEmbeddingFailuresRetryIndependentlyWithoutDuplicatePosts() {
        var article = LaunchNewsCandidate.from("생활", item("지역 교통 정책", "retry"), BoardCategory.GENERAL, clock);
        jobs.submitArticle(article);
        when(model.generateForPublishing(anyString(), anyString())).thenReturn(json("NOT_A_CATEGORY"));
        when(vector.ingest(any())).thenThrow(new IllegalStateException("embedding unavailable"));
        runWorker(2);
        assertThat(posts.count()).isZero();
        assertThat(queue.findAll()).allMatch(job -> job.getStatus() == NewsPublishJob.Status.FAILED);
        assertThat(jobs.claimNext()).isEmpty();

        when(clock.instant()).thenReturn(NOW.plusSeconds(600));
        when(model.generateForPublishing(anyString(), anyString())).thenReturn(json("GENERAL"));
        runWorker(2);
        assertThat(posts.count()).isEqualTo(1);
        assertThat(queue.findByStatus(NewsPublishJob.Status.FAILED)).singleElement()
            .satisfies(job -> assertThat(job.getType()).isEqualTo(NewsPublishJob.Type.NEWS_EMBEDDING));

        when(clock.instant()).thenReturn(NOW.plusSeconds(1200));
        doReturn(new DocumentIngestResult(1, 1)).when(vector).ingest(any());
        runWorker(2);
        assertThat(queue.findAll()).allMatch(job -> job.getStatus() == NewsPublishJob.Status.COMPLETED);
        assertThat(posts.count()).isEqualTo(1);
        verify(model, times(2)).generateForPublishing(anyString(), anyString());
    }

    @Test
    void articleCheckpointRollsBackWithPostAndRestartDoesNotGenerateAgain() {
        var article = LaunchNewsCandidate.from("생활", item("지역 교통 정책", "restart"), BoardCategory.GENERAL, clock);
        var submitted = jobs.submitArticle(article);
        var claimed = jobs.claimNext().orElseThrow();
        if (claimed.getType() == NewsPublishJob.Type.NEWS_EMBEDDING) {
            jobs.complete(claimed.getId(), java.util.Map.of());
            claimed = jobs.claimNext().orElseThrow();
        }
        assertThat(claimed.getId()).isEqualTo(submitted.jobId());
        var draft = new LaunchNewsPostDraft("지역 소식", "본문", "요약", List.of("지역"), BoardCategory.GENERAL);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> recorder.recordNews(draft, article,
            PostPublishOrigin.SYSTEM_BATCH, id -> {
                jobs.recordPost(submitted.jobId(), id);
                throw new IllegalStateException("checkpoint transaction failed");
            })).isInstanceOf(IllegalStateException.class);
        assertThat(posts.count()).isZero();
        assertThat(references.count()).isZero();
        assertThat(jobs.find(submitted.jobId()).createdPostIds()).isEmpty();

        Long postId = recorder.recordNews(draft, article, PostPublishOrigin.SYSTEM_BATCH,
            id -> jobs.recordPost(submitted.jobId(), id));
        jobs.interruptRunning();
        when(clock.instant()).thenReturn(NOW.plusSeconds(600));
        runWorker(3);
        assertThat(posts.count()).isEqualTo(1);
        assertThat(jobs.find(submitted.jobId()).status()).isEqualTo(NewsPublishJob.Status.COMPLETED);
        assertThat(jobs.find(submitted.jobId()).createdPostIds()).containsExactly(postId);
        verifyNoInteractions(model);
    }

    @Test
    void collectedNewsIsPubliclyVisibleAndProducesOneDailyDigestPerCategory() throws Exception {
        when(source.search(any())).thenReturn(List.of(item("컴퓨터 기술 소식", "digital"), item("화장품 소식", "beauty")));
        when(model.generateForPublishing(anyString(), anyString())).thenAnswer(call -> {
            String category = call.<String>getArgument(1).contains("컴퓨터") ? "DIGITAL" : "BEAUTY";
            return json(category).replace("오늘의 뉴스", category + " 기사").replace("기사 요약입니다.", category + " 요약");
        });
        new LaunchNewsPublishScheduler(source, jobs, clock, List.of("기술"), 5).collectNews();
        runWorker(4);

        mvc.perform(get("/api/posts").param("category", "NEWS").param("boardCategory", "DIGITAL"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].title").value("DIGITAL 기사"))
            .andExpect(jsonPath("$.content[0].boardCategory").value("DIGITAL"));
        mvc.perform(get("/api/posts").param("category", "DAILY_DIGEST"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        clearInvocations(model);
        when(model.generateForPublishing(anyString(), anyString())).thenAnswer(call -> {
            String prompt = call.getArgument(1);
            if (prompt.contains("Category: DIGITAL")) {
                assertThat(prompt).contains("DIGITAL 요약").doesNotContain("BEAUTY 요약");
                return "디지털 분야 데일리 요약입니다.";
            }
            assertThat(prompt).contains("Category: BEAUTY", "BEAUTY 요약").doesNotContain("DIGITAL 요약");
            return "뷰티 분야 데일리 요약입니다.";
        });
        when(clock.instant()).thenReturn(NOW.plusSeconds(86400));
        new DailyDigestScheduler(jobs, clock).publishDailyDigest();
        var digestJob = queue.findByStatus(NewsPublishJob.Status.QUEUED).getFirst();
        assertThat(jobs.payload(digestJob, LocalDate.class)).isEqualTo(LocalDate.of(2026, 9, 28));
        mvc.perform(get("/api/admin/news/jobs/{id}", digestJob.getId()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("QUEUED"));
        runWorker(1);
        mvc.perform(get("/api/admin/news/jobs/{id}", digestJob.getId()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.createdPostIds.length()").value(2));
        mvc.perform(get("/api/posts").param("category", "DAILY_DIGEST").param("boardCategory", "BEAUTY"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].content").value("뷰티 분야 데일리 요약입니다."));

        new DailyDigestScheduler(jobs, clock).publishDailyDigest();
        runWorker(1);
        assertThat(posts.count()).isEqualTo(4);
        verify(model, times(2)).generateForPublishing(anyString(), anyString());
        verify(source).search(any());
        verifyNoInteractions(search);
    }

    private void runWorker(int count) {
        var worker = new NewsJobWorker(jobs, legacy, digest, articles);
        try { for (int i = 0; i < count; i++) worker.runNext(); }
        finally { worker.stop(); }
    }

    private NewsSourceItem item(String title, String id) {
        String url = "https://news.example.com/" + id;
        return new NewsSourceItem(title, "기사의 사실에 대한 설명입니다.", url, url,
            "Mon, 28 Sep 2026 10:00:00 +0900");
    }

    private String json(String category) {
        return """
            {"title":"오늘의 뉴스","content":"기사에 근거한 본문입니다.",
             "summary":"기사 요약입니다.","tags":["뉴스"],"boardCategory":"%s"}
            """.formatted(category);
    }
}
