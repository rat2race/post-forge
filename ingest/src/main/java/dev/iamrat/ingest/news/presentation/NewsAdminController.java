package dev.iamrat.ingest.news.presentation;

import dev.iamrat.core.account.UserPrincipal;
import dev.iamrat.ingest.news.application.IngestProductNewsUseCase;
import dev.iamrat.ingest.news.application.NewsJobService;
import dev.iamrat.ingest.news.application.NewsJobView;
import dev.iamrat.ingest.news.application.ProductNewsIngestResult;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class NewsAdminController {

    private final IngestProductNewsUseCase ingestProductNewsUseCase;
    private final NewsJobService newsJobService;
    private final Clock clock;

    @PostMapping("/api/admin/news-documents/manual")
    public ResponseEntity<ProductNewsIngestResult> ingestProductNews(
        @RequestBody @Valid ProductNewsIngestRequest request
    ) {
        return ResponseEntity.ok(ingestProductNewsUseCase.ingest(
            request.keyword(),
            request.displayCount(),
            request.topics()
        ));
    }

    @PostMapping("/api/admin/launch-news/manual")
    public ResponseEntity<NewsJobView> publishLaunchNews(
        @RequestBody @Valid LaunchNewsPublishRequest request,
        @AuthenticationPrincipal UserPrincipal actor,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return accepted(newsJobService.submitLaunch(request.toCommand(), actor.getAccountId(), idempotencyKey));
    }

    @PostMapping("/api/admin/news/digest")
    public ResponseEntity<NewsJobView> publishDailyDigest(
        @RequestBody(required = false) DailyDigestPublishRequest request,
        @AuthenticationPrincipal UserPrincipal actor,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        DailyDigestPublishRequest effectiveRequest = request == null
            ? new DailyDigestPublishRequest(null)
            : request;
        return accepted(newsJobService.submitDigest(
            effectiveRequest.newsDateOrYesterday(clock), actor.getAccountId(), idempotencyKey));
    }

    private ResponseEntity<NewsJobView> accepted(NewsJobView job) {
        return ResponseEntity.accepted()
            .location(URI.create("/api/admin/news/jobs/" + job.jobId()))
            .body(job);
    }
}
