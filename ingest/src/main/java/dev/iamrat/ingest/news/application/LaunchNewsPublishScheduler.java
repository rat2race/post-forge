package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.PostPublishOrigin;
import dev.iamrat.ingest.news.domain.TrackedKeyword;
import dev.iamrat.ingest.news.infrastructure.persistence.TrackedKeywordRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ingest.news.launch.scheduler.enabled", havingValue = "true")
public class LaunchNewsPublishScheduler {

    private final TrackedKeywordRepository trackedKeywordRepository;
    private final PublishLaunchNewsUseCase publishLaunchNewsUseCase;

    @Scheduled(cron = "${ingest.news.launch.cron:0 30 * * * *}")
    public void publishTrackedLaunchNews() {
        trackedKeywordRepository.findByEnabledTrue()
            .forEach(this::publishLaunchNews);
    }

    private void publishLaunchNews(TrackedKeyword trackedKeyword) {
        publishLaunchNewsUseCase.publish(new LaunchNewsPublishCommand(
            trackedKeyword.getKeyword(),
            trackedKeyword.getDisplayCount(),
            null,
            List.of(),
            trackedKeyword.getCategory(),
            PostPublishOrigin.SYSTEM_BATCH
        ));
    }
}
