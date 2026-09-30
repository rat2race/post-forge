package dev.iamrat.ingest.news.presentation;

import dev.iamrat.ingest.news.application.DailyDigestPublishResult;
import dev.iamrat.ingest.news.application.PublishDailyDigestUseCase;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class NewsAdminController {

    private final PublishDailyDigestUseCase publishDailyDigestUseCase;
    private final Clock clock;

    @PostMapping("/api/admin/news/digest")
    public ResponseEntity<DailyDigestPublishResult> publishDailyDigest(
        @RequestBody(required = false) DailyDigestPublishRequest request
    ) {
        DailyDigestPublishRequest effectiveRequest = request == null
            ? new DailyDigestPublishRequest(null)
            : request;
        return ResponseEntity.ok(
            publishDailyDigestUseCase.publish(effectiveRequest.newsDateOrYesterday(clock))
        );
    }
}
