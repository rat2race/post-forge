package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.source.news.application.NewsSourceClient;
import dev.iamrat.source.news.application.NewsSourceQuery;
import java.time.Clock;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(
    name = {"ingest.news.launch.scheduler.enabled", "source.naver-news.enabled"},
    havingValue = "true"
)
public class LaunchNewsPublishScheduler {
    private final NewsSourceClient source;
    private final NewsJobService jobs;
    private final Clock clock;
    private final List<String> queries;
    private final int displayCount;

    public LaunchNewsPublishScheduler(NewsSourceClient source, NewsJobService jobs, Clock clock,
                                     @Value("${ingest.news.launch.queries:기술,생활}") List<String> queries,
                                     @Value("${ingest.news.launch.display-count:5}") int displayCount) {
        this.source = source;
        this.jobs = jobs;
        this.clock = clock;
        this.queries = queries.stream().map(String::trim).filter(query -> !query.isEmpty()).distinct().toList();
        if (this.queries.isEmpty() || displayCount < 1 || displayCount > 100) {
            throw new IllegalArgumentException("뉴스 검색어와 1~100 범위의 수집 건수가 필요합니다");
        }
        this.displayCount = displayCount;
    }

    @Scheduled(cron = "${ingest.news.launch.cron:0 */10 * * * *}", zone = "Asia/Seoul")
    public void collectNews() {
        for (String query : queries) {
            try {
                var items = source.search(new NewsSourceQuery(query, displayCount, "date"));
                for (var item : items) {
                    try {
                        jobs.submitArticle(LaunchNewsCandidate.from(query, item, BoardCategory.GENERAL, clock));
                    } catch (RuntimeException exception) {
                        log.warn("뉴스 기사 저장 실패. query={}, link={}", query, item.link(), exception);
                    }
                }
                log.info("뉴스 수집 처리 완료. query={}, received={}", query, items.size());
            } catch (RuntimeException exception) {
                log.warn("뉴스 검색 실패. query={}", query, exception);
            }
        }
    }
}
