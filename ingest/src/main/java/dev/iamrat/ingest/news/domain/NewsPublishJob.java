package dev.iamrat.ingest.news.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "news_publish_jobs", indexes = @Index(name = "idx_news_jobs_queue", columnList = "status,created_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NewsPublishJob {
    public enum Type { LAUNCH_NEWS, DAILY_DIGEST, NEWS_ARTICLE, NEWS_EMBEDDING }
    public enum Status { QUEUED, RUNNING, COMPLETED, COMPLETED_WITH_ERRORS, FAILED, INTERRUPTED }

    @Id private UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private Type type;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private Status status;
    @Column(name = "request_key", nullable = false, unique = true, length = 200) private String requestKey;
    @Column(name = "requested_by", nullable = false) private Long requestedBy;
    @Column(nullable = false, columnDefinition = "text") private String payload;
    @Column(name = "created_post_ids", nullable = false, columnDefinition = "text") private String createdPostIds;
    @Column(columnDefinition = "text") private String result;
    @Column(name = "error_code", length = 60) private String errorCode;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "finished_at") private Instant finishedAt;
    @Column(name = "next_attempt_at") private Instant nextAttemptAt;

    public NewsPublishJob(Type type, String payload, String requestKey, Long requestedBy, Instant now) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.status = Status.QUEUED;
        this.payload = payload;
        this.requestKey = requestKey;
        this.requestedBy = requestedBy;
        this.createdPostIds = "[]";
        this.createdAt = now;
    }

    public void start(Instant now) {
        status = Status.RUNNING;
        startedAt = now;
        finishedAt = null;
        errorCode = null;
        nextAttemptAt = null;
    }
    public void checkpoint(String postIds) { createdPostIds = postIds; }
    public void complete(String result, Status status, String errorCode, Instant now) {
        this.result = result;
        this.status = status;
        this.errorCode = errorCode;
        finishedAt = now;
        nextAttemptAt = null;
    }
    public void fail(Status status, String code, Instant now) {
        this.status = status;
        errorCode = code;
        finishedAt = now;
        if (type == Type.NEWS_ARTICLE || type == Type.NEWS_EMBEDDING) {
            nextAttemptAt = now.plusSeconds(600);
        }
    }
}
