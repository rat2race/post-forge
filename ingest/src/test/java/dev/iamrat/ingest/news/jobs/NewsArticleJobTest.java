package dev.iamrat.ingest.news.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.ingest.news.application.LaunchNewsCandidate;
import dev.iamrat.ingest.news.application.NewsJobService;
import dev.iamrat.ingest.news.domain.NewsPublishJob;
import dev.iamrat.ingest.news.infrastructure.persistence.NewsJobRepository;
import dev.iamrat.source.news.application.NewsSourceItem;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@Import({NewsJobService.class, NewsArticleJobTest.Config.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class NewsArticleJobTest {
    private static final Instant NOW = Instant.parse("2026-09-28T01:00:00Z");
    @Autowired NewsJobService jobs;
    @Autowired NewsJobRepository repository;
    @Autowired Clock clock;

    @BeforeEach
    void time() {
        when(clock.instant()).thenReturn(NOW);
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @AfterEach
    void clean() { repository.deleteAll(); }

    @Test
    void storesOneArticleAndOneEmbeddingJobDespiteChangedQueryOrSummary() {
        var first = jobs.submitArticle(article("기술", "처음 수집한 설명"));
        var duplicate = jobs.submitArticle(article("생활", "수정된 설명"));

        assertThat(duplicate.jobId()).isEqualTo(first.jobId());
        assertThat(repository.findAll()).extracting(NewsPublishJob::getType)
            .containsExactlyInAnyOrder(NewsPublishJob.Type.NEWS_ARTICLE, NewsPublishJob.Type.NEWS_EMBEDDING);
        var persisted = repository.findById(first.jobId()).orElseThrow();
        assertThat(jobs.payload(persisted, LaunchNewsCandidate.class).description()).isEqualTo("처음 수집한 설명");
    }

    @Test
    void retriesFailedArticlesAfterTenMinutesWithoutBlockingOtherQueuedWork() {
        jobs.submitArticle(article("기술", "설명"));
        var claimed = jobs.claimNext().orElseThrow();
        jobs.fail(claimed.getId());
        assertThat(jobs.find(claimed.getId()).status()).isEqualTo(NewsPublishJob.Status.FAILED);
        assertThat(jobs.find(claimed.getId()).nextAttemptAt()).isEqualTo(NOW.plusSeconds(600));

        var other = jobs.claimNext().orElseThrow();
        assertThat(other.getId()).isNotEqualTo(claimed.getId());
        jobs.complete(other.getId(), java.util.Map.of());
        assertThat(jobs.claimNext()).isEmpty();

        when(clock.instant()).thenReturn(NOW.plusSeconds(600));
        assertThat(jobs.claimNext().orElseThrow().getId()).isEqualTo(claimed.getId());
        assertThat(jobs.find(claimed.getId()).status()).isEqualTo(NewsPublishJob.Status.RUNNING);
    }

    @Test
    void interruptedArticleWorkIsRetryableButCompletedWorkIsNeverClaimedAgain() {
        jobs.submitArticle(article("기술", "설명"));
        var running = jobs.claimNext().orElseThrow();
        jobs.interruptRunning();
        assertThat(jobs.find(running.getId()).status()).isEqualTo(NewsPublishJob.Status.INTERRUPTED);
        var queued = jobs.claimNext().orElseThrow();
        jobs.complete(queued.getId(), java.util.Map.of());
        when(clock.instant()).thenReturn(NOW.plusSeconds(600));
        assertThat(jobs.claimNext().orElseThrow().getId()).isEqualTo(running.getId());
        jobs.complete(running.getId(), java.util.Map.of());
        assertThat(jobs.claimNext()).isEmpty();
    }

    @Test
    void simultaneousCollectorsCommitOnlyOnePairOfArticleJobs() throws Exception {
        var barrier = new java.util.concurrent.CyclicBarrier(2);
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                barrier.await();
                return jobs.submitArticle(article("기술", "첫 검색 결과")).jobId();
            });
            var second = executor.submit(() -> {
                barrier.await();
                return jobs.submitArticle(article("생활", "다른 검색 결과")).jobId();
            });
            assertThat(first.get(10, java.util.concurrent.TimeUnit.SECONDS))
                .isEqualTo(second.get(10, java.util.concurrent.TimeUnit.SECONDS));
        }
        assertThat(repository.count()).isEqualTo(2);
    }

    private LaunchNewsCandidate article(String query, String description) {
        return new LaunchNewsCandidate(query, new NewsSourceItem("일반 뉴스", description,
            "https://example.com/news/1", "https://example.com/news/1", "Mon, 28 Sep 2026 10:00:00 +0900"),
            "https://example.com/news/1", "https://example.com/news/1", "example.com", null, BoardCategory.GENERAL);
    }

    @TestConfiguration
    @EntityScan(basePackageClasses = NewsPublishJob.class)
    @EnableJpaRepositories(basePackageClasses = NewsJobRepository.class)
    static class Config {
        @Bean Clock clock() { return mock(Clock.class); }
        @Bean ObjectMapper mapper() { return new ObjectMapper().registerModule(new JavaTimeModule()); }
    }
}
