package dev.iamrat.ingest.news.application;

import dev.iamrat.ingest.news.domain.NewsPublishJob;
import jakarta.annotation.PreDestroy;
import java.time.LocalDate;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ingest.news.jobs.worker-enabled", havingValue = "true", matchIfMissing = true)
public class NewsJobWorker {
    private final AtomicBoolean started = new AtomicBoolean();
    private volatile boolean stopping;
    private final NewsJobService jobs;
    private final PublishLaunchNewsUseCase launch;
    private final PublishDailyDigestUseCase digest;
    private final NewsArticleProcessor articles;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "news-publish-worker");
        thread.setDaemon(true);
        return thread;
    });

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (stopping || !started.compareAndSet(false, true)) return;
        // ponytail: enable one worker instance only; add fenced leases before scaling workers across replicas.
        jobs.interruptRunning();
        executor.scheduleWithFixedDelay(this::runNext, 0, 1, TimeUnit.SECONDS);
    }

    public void runNext() {
        if (stopping) return;
        try { jobs.claimNext().ifPresent(this::process); }
        catch (RuntimeException e) { log.error("News job worker could not claim or update work", e); }
    }

    private void process(NewsPublishJob job) {
        try {
            if (stopping) { jobs.interrupt(job.getId()); return; }
            Object result = switch (job.getType()) {
                case LAUNCH_NEWS -> launch.publish(jobs.payload(job, LaunchNewsPublishCommand.class),
                    postId -> checkpoint(job.getId(), postId));
                case DAILY_DIGEST -> digest.publish(jobs.payload(job, LocalDate.class),
                    postId -> checkpoint(job.getId(), postId));
                case NEWS_ARTICLE -> publishArticle(job);
                case NEWS_EMBEDDING -> articles.embed(jobs.payload(job, LaunchNewsCandidate.class));
            };
            if (stopping || Thread.currentThread().isInterrupted()) jobs.interrupt(job.getId());
            else jobs.complete(job.getId(), result);
        } catch (RuntimeException e) {
            if (stopping || Thread.currentThread().isInterrupted()) jobs.interrupt(job.getId());
            else {
                jobs.fail(job.getId());
                log.error("News job failed: jobId={}, type={}", job.getId(), job.getType(), e);
            }
        }
    }

    private LaunchNewsPublishResult publishArticle(NewsPublishJob job) {
        var article = jobs.payload(job, LaunchNewsCandidate.class);
        var createdPostIds = jobs.find(job.getId()).createdPostIds();
        if (!createdPostIds.isEmpty()) {
            return new LaunchNewsPublishResult(article.keyword(), createdPostIds, List.of());
        }
        return articles.publish(article, postId -> checkpoint(job.getId(), postId));
    }

    private void checkpoint(UUID jobId, Long postId) {
        if (stopping || Thread.currentThread().isInterrupted()) {
            throw new IllegalStateException("Worker stopped before publication commit");
        }
        jobs.recordPost(jobId, postId);
    }

    @PreDestroy
    public void stop() {
        stopping = true;
        executor.shutdownNow();
    }
}
