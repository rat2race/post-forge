package dev.iamrat.ingest.news.application;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import dev.iamrat.ingest.news.domain.NewsPublishJob;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NewsJobView(UUID jobId, NewsPublishJob.Type type, NewsPublishJob.Status status,
                          List<Long> createdPostIds, JsonNode result, String errorCode,
                          Instant createdAt, Instant startedAt, Instant finishedAt, Instant nextAttemptAt) {
    @JsonProperty
    public String statusUrl() { return "/api/admin/news/jobs/" + jobId; }
}
