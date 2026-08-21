package dev.iamrat.core.board.post;

import java.util.List;

public record PostWriteCommand(
    String title,
    String content,
    String summary,
    List<String> tags,
    Long accountId,
    String nickname,
    PostCategory category,
    BoardCategory boardCategory,
    PostPublishOrigin publishOrigin
) {
    public PostWriteCommand(
        String title,
        String content,
        String summary,
        List<String> tags,
        Long accountId,
        String nickname,
        PostCategory category
    ) {
        this(title, content, summary, tags, accountId, nickname, category, null, PostPublishOrigin.USER);
    }

    public PostWriteCommand {
        if (publishOrigin == null) {
            publishOrigin = PostPublishOrigin.USER;
        }
    }
}
