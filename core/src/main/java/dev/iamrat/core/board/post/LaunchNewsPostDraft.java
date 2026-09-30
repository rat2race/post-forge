package dev.iamrat.core.board.post;

import java.util.List;

public record LaunchNewsPostDraft(
    String title,
    String content,
    String summary,
    List<String> tags,
    BoardCategory boardCategory
) {
    public LaunchNewsPostDraft(String title, String content, String summary, List<String> tags) {
        this(title, content, summary, tags, BoardCategory.GENERAL);
    }

    public LaunchNewsPostDraft {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
