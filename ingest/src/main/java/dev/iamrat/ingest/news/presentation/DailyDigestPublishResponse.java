package dev.iamrat.ingest.news.presentation;

import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.ingest.news.application.DailyDigestPublishResult;
import dev.iamrat.ingest.news.application.DailyDigestSkipReason;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record DailyDigestPublishResponse(
    LocalDate newsDate,
    int publishedCount,
    int skippedCount,
    List<Long> createdPostIds,
    Map<BoardCategory, DailyDigestSkipReason> skips
) {
    public static DailyDigestPublishResponse from(DailyDigestPublishResult result) {
        return new DailyDigestPublishResponse(
            result.newsDate(),
            result.publishedCount(),
            result.skippedCount(),
            result.createdPostIds(),
            result.skips()
        );
    }
}
