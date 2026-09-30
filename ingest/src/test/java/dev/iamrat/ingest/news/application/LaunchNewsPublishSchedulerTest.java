package dev.iamrat.ingest.news.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import dev.iamrat.source.news.application.NewsSourceClient;
import dev.iamrat.source.news.application.NewsSourceItem;
import dev.iamrat.source.news.application.NewsSourceQuery;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LaunchNewsPublishSchedulerTest {
    private final NewsSourceClient source = mock(NewsSourceClient.class);
    private final NewsJobService jobs = mock(NewsJobService.class);

    @Test
    void collectsAllReturnedArticlesWithoutLaunchOrAdvertisingFilters() {
        var scheduler = new LaunchNewsPublishScheduler(source, jobs, Clock.systemUTC(), List.of("기술"), 5);
        when(source.search(new NewsSourceQuery("기술", 5, "date"))).thenReturn(List.of(
            article("도시의 교통 정책", "https://example.com/1?utm_source=naver"),
            article("지역 행사 할인 소식", "https://example.com/2")));

        scheduler.collectNews();

        var saved = ArgumentCaptor.forClass(LaunchNewsCandidate.class);
        verify(jobs, times(2)).submitArticle(saved.capture());
        assertThat(saved.getAllValues()).extracting(LaunchNewsCandidate::canonicalUrl)
            .containsExactly("https://example.com/1", "https://example.com/2");
        assertThat(saved.getAllValues()).extracting(LaunchNewsCandidate::title)
            .containsExactly("도시의 교통 정책", "지역 행사 할인 소식");
    }

    @Test
    void continuesAfterFailedSearchOrArticleSave() {
        var scheduler = new LaunchNewsPublishScheduler(source, jobs, Clock.systemUTC(), List.of("기술", "생활"), 5);
        when(source.search(new NewsSourceQuery("기술", 5, "date"))).thenThrow(new IllegalStateException("unavailable"));
        when(source.search(new NewsSourceQuery("생활", 5, "date"))).thenReturn(List.of(
            article("첫 기사", "https://example.com/1"), article("다음 기사", "https://example.com/2")));
        when(jobs.submitArticle(any())).thenThrow(new IllegalStateException("database failure")).thenReturn(null);

        scheduler.collectNews();

        var saved = ArgumentCaptor.forClass(LaunchNewsCandidate.class);
        verify(jobs, times(2)).submitArticle(saved.capture());
        assertThat(saved.getAllValues()).extracting(LaunchNewsCandidate::title).containsExactly("첫 기사", "다음 기사");
    }

    private NewsSourceItem article(String title, String url) {
        return new NewsSourceItem(title, "기사 설명", url, url, "Mon, 28 Sep 2026 10:00:00 +0900");
    }
}
