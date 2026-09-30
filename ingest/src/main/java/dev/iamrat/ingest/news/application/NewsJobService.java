package dev.iamrat.ingest.news.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.ingest.news.domain.NewsPublishJob;
import dev.iamrat.ingest.news.infrastructure.persistence.NewsJobRepository;
import dev.iamrat.ingest.support.error.IngestErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class NewsJobService {
    private final NewsJobRepository repository;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public NewsJobService(NewsJobRepository repository, ObjectMapper mapper, Clock clock,
                          PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public NewsJobView submitLaunch(LaunchNewsPublishCommand command, Long requestedBy, String key) {
        return submit(NewsPublishJob.Type.LAUNCH_NEWS, encode(command), requestedBy, key);
    }

    public NewsJobView submitDigest(LocalDate date, Long requestedBy, String key) {
        return submit(NewsPublishJob.Type.DAILY_DIGEST, encode(date), requestedBy, key);
    }

    public NewsJobView submitArticle(LaunchNewsCandidate article) {
        if (article.canonicalUrl() == null || article.canonicalUrl().isBlank()) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }
        String identity;
        try {
            identity = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(article.canonicalUrl().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
        String key = "0:NEWS_ARTICLE:" + identity;
        String embeddingKey = "0:NEWS_EMBEDDING:" + identity;
        try {
            return transactions.execute(status -> repository.findByRequestKey(key)
                .map(this::view)
                .orElseGet(() -> {
                    String payload = encode(article);
                    var job = repository.saveAndFlush(new NewsPublishJob(
                        NewsPublishJob.Type.NEWS_ARTICLE, payload, key, 0L, clock.instant()));
                    repository.saveAndFlush(new NewsPublishJob(
                        NewsPublishJob.Type.NEWS_EMBEDDING, payload, embeddingKey, 0L, clock.instant()));
                    return view(job);
                }));
        } catch (DataIntegrityViolationException exception) {
            // Both work records commit together; concurrent collection reuses the first snapshot.
            return repository.findByRequestKey(key).map(this::view).orElseThrow(() -> exception);
        }
    }

    private NewsJobView submit(NewsPublishJob.Type type, String payload, Long requestedBy, String key) {
        if (requestedBy == null || requestedBy < 0 || (key != null && (key.isBlank() || key.length() > 100))) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT);
        }
        String requestKey = requestedBy + ":" + type + ":" + (key == null ? UUID.randomUUID() : key);
        try {
            return transactions.execute(status -> repository.findByRequestKey(requestKey)
                .map(existing -> existingSubmission(existing, payload))
                .orElseGet(() -> view(repository.saveAndFlush(
                    new NewsPublishJob(type, payload, requestKey, requestedBy, clock.instant())))));
        } catch (DataIntegrityViolationException exception) {
            // A simultaneous request may have committed the same idempotency key.
            return repository.findByRequestKey(requestKey)
                .map(existing -> existingSubmission(existing, payload))
                .orElseThrow(() -> exception);
        }
    }

    private NewsJobView existingSubmission(NewsPublishJob job, String payload) {
        if (!job.getPayload().equals(payload)) {
            throw new CustomException(IngestErrorCode.JOB_REQUEST_CONFLICT);
        }
        return view(job);
    }

    @Transactional(readOnly = true)
    public NewsJobView find(UUID id) { return view(require(id)); }

    @Transactional
    public Optional<NewsPublishJob> claimNext() {
        return repository.findReady(clock.instant(), PageRequest.of(0, 1)).stream().findFirst()
            .map(job -> { job.start(clock.instant()); return job; });
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordPost(UUID id, Long postId) {
        NewsPublishJob job = repository.findLockedById(id).orElseThrow();
        if (job.getStatus() != NewsPublishJob.Status.RUNNING) {
            throw new IllegalStateException("Publishing job no longer owns this work");
        }
        List<Long> ids = new ArrayList<>(postIds(job));
        if (!ids.contains(postId)) ids.add(postId);
        job.checkpoint(encode(ids));
    }

    @Transactional
    public void complete(UUID id, Object result) {
        NewsPublishJob job = require(id);
        if (job.getStatus() != NewsPublishJob.Status.RUNNING) return;
        boolean generationFailed = result instanceof LaunchNewsPublishResult launch
            && launch.skips().stream().anyMatch(skip -> skip.reason() == LaunchNewsSkipReason.AI_GENERATION_FAILED)
            || result instanceof DailyDigestPublishResult digest
            && digest.skips().containsValue(DailyDigestSkipReason.AI_GENERATION_FAILED);
        NewsPublishJob.Status status = generationFailed
            ? (postIds(job).isEmpty() ? NewsPublishJob.Status.FAILED : NewsPublishJob.Status.COMPLETED_WITH_ERRORS)
            : NewsPublishJob.Status.COMPLETED;
        job.complete(encode(result), status, generationFailed ? "AI_GENERATION_FAILED" : null, clock.instant());
    }

    @Transactional
    public void fail(UUID id) {
        require(id).fail(NewsPublishJob.Status.FAILED, "NEWS_JOB_FAILED", clock.instant());
    }

    @Transactional
    public void interrupt(UUID id) {
        NewsPublishJob job = require(id);
        if (job.getStatus() == NewsPublishJob.Status.RUNNING) {
            job.fail(NewsPublishJob.Status.INTERRUPTED, "WORKER_INTERRUPTED", clock.instant());
        }
    }

    @Transactional
    public void interruptRunning() {
        repository.findByStatus(NewsPublishJob.Status.RUNNING).forEach(job ->
            job.fail(NewsPublishJob.Status.INTERRUPTED, "WORKER_INTERRUPTED", clock.instant()));
    }

    public <T> T payload(NewsPublishJob job, Class<T> type) {
        try { return mapper.readValue(job.getPayload(), type); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Invalid stored job payload", e); }
    }

    private NewsPublishJob require(UUID id) {
        return repository.findById(id).orElseThrow(() -> new CustomException(CommonErrorCode.RESOURCE_NOT_FOUND));
    }

    private String encode(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Cannot encode job data", e); }
    }

    private List<Long> postIds(NewsPublishJob job) {
        try { return mapper.readValue(job.getCreatedPostIds(), new TypeReference<List<Long>>() {}); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Invalid stored job progress", e); }
    }

    private NewsJobView view(NewsPublishJob job) {
        try {
            return new NewsJobView(job.getId(), job.getType(), job.getStatus(), postIds(job),
                job.getResult() == null ? null : mapper.readTree(job.getResult()), job.getErrorCode(),
                job.getCreatedAt(), job.getStartedAt(), job.getFinishedAt(), job.getNextAttemptAt());
        } catch (JsonProcessingException e) { throw new IllegalStateException("Invalid stored job result", e); }
    }
}
