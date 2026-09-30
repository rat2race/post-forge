package dev.iamrat.ingest.news.jobs;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.ingest.news.application.LaunchNewsPublishCommand;
import dev.iamrat.ingest.news.application.NewsJobService;
import dev.iamrat.ingest.news.application.NewsJobWorker;
import dev.iamrat.ingest.news.application.NewsArticleProcessor;
import dev.iamrat.ingest.news.application.PublishLaunchNewsUseCase;
import dev.iamrat.ingest.news.application.PublishDailyDigestUseCase;
import dev.iamrat.ingest.news.application.DailyDigestPublishResult;
import dev.iamrat.ingest.news.application.DailyDigestSkipReason;
import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.ingest.news.domain.NewsPublishJob;
import dev.iamrat.ingest.news.infrastructure.persistence.NewsJobRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@DataJpaTest
@Import({NewsJobService.class, NewsJobServiceTest.Config.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class NewsJobServiceTest {
    @Autowired NewsJobService jobs;
    @Autowired NewsJobRepository repository;
    @Autowired PlatformTransactionManager transactionManager;

    @org.junit.jupiter.api.AfterEach
    void clean() { repository.deleteAll(); }

    @Test
    void commitsJobsAndReusesIdempotencyKeyOnlyForSamePayload() {
        var date = LocalDate.of(2026, 9, 21);
        var job = jobs.submitDigest(date, 42L, "request-1");
        assertThat(job.status()).isEqualTo(NewsPublishJob.Status.QUEUED);
        assertThat(repository.count()).isEqualTo(1);
        assertThat(jobs.submitDigest(date, 42L, "request-1").jobId()).isEqualTo(job.jobId());
        assertThatThrownBy(() -> jobs.submitDigest(date.plusDays(1), 42L, "request-1"))
            .isInstanceOf(CustomException.class);
        assertThat(jobs.submitDigest(date, 43L, "request-1").jobId()).isNotEqualTo(job.jobId());
    }

    @Test
    void checkpointsJoinCallerTransactionAndRecoveryKeepsCommittedPosts() {
        var job = jobs.submitDigest(LocalDate.of(2026, 9, 21), 42L, null);
        assertThat(jobs.claimNext().orElseThrow().getId()).isEqualTo(job.jobId());
        var tx = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> tx.execute(status -> {
            jobs.recordPost(job.jobId(), 10L);
            throw new IllegalStateException("post transaction failed");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jobs.find(job.jobId()).createdPostIds()).isEmpty();
        tx.executeWithoutResult(status -> jobs.recordPost(job.jobId(), 11L));
        var queued = jobs.submitDigest(LocalDate.of(2026, 9, 22), 42L, null);
        jobs.interruptRunning();
        assertThat(jobs.find(job.jobId()).status()).isEqualTo(NewsPublishJob.Status.INTERRUPTED);
        assertThat(jobs.find(job.jobId()).createdPostIds()).containsExactly(11L);
        assertThat(jobs.find(queued.jobId()).status()).isEqualTo(NewsPublishJob.Status.QUEUED);
    }

    @Test
    void failureDoesNotExposeRawUpstreamMessage() {
        var job = jobs.submitLaunch(new LaunchNewsPublishCommand("test", 1, 1, List.of(), null, null), 42L, null);
        jobs.claimNext();
        jobs.fail(job.jobId());
        assertThat(jobs.find(job.jobId()).status()).isEqualTo(NewsPublishJob.Status.FAILED);
        assertThat(jobs.find(job.jobId()).errorCode()).isEqualTo("NEWS_JOB_FAILED");
    }

    @Test
    void workerExecutesOutsideTransactionAndStoresResult() {
        var date = LocalDate.of(2026, 9, 21);
        var job = jobs.submitDigest(date, 42L, null);
        var launch = mock(PublishLaunchNewsUseCase.class);
        var digest = mock(PublishDailyDigestUseCase.class);
        when(digest.publish(eq(date), any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            Consumer<Long> checkpoint = invocation.getArgument(1);
            new TransactionTemplate(transactionManager).executeWithoutResult(tx -> checkpoint.accept(13L));
            return new DailyDigestPublishResult(date, List.of(13L), Map.of());
        });
        var worker = new NewsJobWorker(jobs, launch, digest, mock(NewsArticleProcessor.class));
        try { worker.runNext(); }
        finally { worker.stop(); }
        var result = jobs.find(job.jobId());
        assertThat(result.status()).isEqualTo(NewsPublishJob.Status.COMPLETED);
        assertThat(result.createdPostIds()).containsExactly(13L);
        assertThat(result.result().get("publishedCount").asInt()).isEqualTo(1);
        assertThat(result.finishedAt()).isNotNull();
        verifyNoInteractions(launch);
    }

    @Test
    void workerReportsAllGenerationFailuresInsteadOfCompletion() {
        var date = LocalDate.of(2026, 9, 21);
        var job = jobs.submitDigest(date, 42L, null);
        var digest = mock(PublishDailyDigestUseCase.class);
        when(digest.publish(eq(date), any())).thenReturn(new DailyDigestPublishResult(date, List.of(),
            Map.of(BoardCategory.DIGITAL, DailyDigestSkipReason.AI_GENERATION_FAILED)));
        var worker = new NewsJobWorker(jobs, mock(PublishLaunchNewsUseCase.class), digest, mock(NewsArticleProcessor.class));
        try { worker.runNext(); }
        finally { worker.stop(); }
        assertThat(jobs.find(job.jobId()).status()).isEqualTo(NewsPublishJob.Status.FAILED);
        assertThat(jobs.find(job.jobId()).result().get("skippedCount").asInt()).isEqualTo(1);
    }

    @Test
    void shutdownIsInterruptedEvenWhenTheGeneratorReturnsNormally() {
        var date = LocalDate.of(2026, 9, 21);
        var job = jobs.submitDigest(date, 42L, null);
        var digest = mock(PublishDailyDigestUseCase.class);
        var worker = new NewsJobWorker(jobs, mock(PublishLaunchNewsUseCase.class), digest, mock(NewsArticleProcessor.class));
        when(digest.publish(eq(date), any())).thenAnswer(invocation -> {
            worker.stop();
            return new DailyDigestPublishResult(date, List.of(), Map.of());
        });
        try { worker.runNext(); }
        finally { worker.stop(); }
        assertThat(jobs.find(job.jobId()).status()).isEqualTo(NewsPublishJob.Status.INTERRUPTED);
    }

    @Test
    void workerReportsPartialFailureWithCommittedPostIds() {
        var date = LocalDate.of(2026, 9, 21);
        var job = jobs.submitDigest(date, 42L, null);
        var digest = mock(PublishDailyDigestUseCase.class);
        when(digest.publish(eq(date), any())).thenAnswer(invocation -> {
            Consumer<Long> checkpoint = invocation.getArgument(1);
            new TransactionTemplate(transactionManager).executeWithoutResult(tx -> checkpoint.accept(14L));
            return new DailyDigestPublishResult(date, List.of(14L),
                Map.of(BoardCategory.SPORTS, DailyDigestSkipReason.AI_GENERATION_FAILED));
        });
        var worker = new NewsJobWorker(jobs, mock(PublishLaunchNewsUseCase.class), digest, mock(NewsArticleProcessor.class));
        try { worker.runNext(); }
        finally { worker.stop(); }
        assertThat(jobs.find(job.jobId()).status()).isEqualTo(NewsPublishJob.Status.COMPLETED_WITH_ERRORS);
        assertThat(jobs.find(job.jobId()).createdPostIds()).containsExactly(14L);
    }

    @Test
    void shutdownExceptionIsInterruptedAndDoesNotStartMoreJobs() {
        var date = LocalDate.of(2026, 9, 21);
        var job = jobs.submitDigest(date, 42L, null);
        var digest = mock(PublishDailyDigestUseCase.class);
        var worker = new NewsJobWorker(jobs, mock(PublishLaunchNewsUseCase.class), digest, mock(NewsArticleProcessor.class));
        when(digest.publish(eq(date), any())).thenAnswer(invocation -> {
            worker.stop();
            throw new IllegalStateException("cancelled during shutdown");
        });
        try {
            worker.runNext();
            worker.runNext();
        } finally { worker.stop(); }
        assertThat(jobs.find(job.jobId()).status()).isEqualTo(NewsPublishJob.Status.INTERRUPTED);
        verify(digest, times(1)).publish(eq(date), any());
    }

    @TestConfiguration
    @EntityScan(basePackageClasses = NewsPublishJob.class)
    @EnableJpaRepositories(basePackageClasses = NewsJobRepository.class)
    static class Config {
        @Bean Clock clock() { return Clock.systemUTC(); }
        @Bean ObjectMapper objectMapper() { return new ObjectMapper().registerModule(new JavaTimeModule()); }
    }
}
