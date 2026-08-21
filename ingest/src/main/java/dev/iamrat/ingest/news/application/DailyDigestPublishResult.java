package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.BoardCategory;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record DailyDigestPublishResult(
    LocalDate newsDate,
    List<Long> createdPostIds,
    Map<BoardCategory, DailyDigestSkipReason> skips
) {
    public DailyDigestPublishResult {
        createdPostIds = createdPostIds == null ? List.of() : List.copyOf(createdPostIds);
        skips = skips == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(skips));
    }

    public int publishedCount() {
        return createdPostIds.size();
    }

    public int skippedCount() {
        return skips.size();
    }
}
