package dev.iamrat.ingest.news.presentation;

import dev.iamrat.ingest.news.application.NewsJobService;
import dev.iamrat.ingest.news.application.NewsJobView;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class NewsJobController {

    private final NewsJobService newsJobService;

    @GetMapping("/api/admin/news/jobs/{jobId}")
    public ResponseEntity<NewsJobView> find(@PathVariable UUID jobId) {
        return ResponseEntity.ok(newsJobService.find(jobId));
    }
}
