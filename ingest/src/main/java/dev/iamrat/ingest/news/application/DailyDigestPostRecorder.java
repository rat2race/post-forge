package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.PostWriteCommand;
import dev.iamrat.core.board.post.PostWriter;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DailyDigestPostRecorder {
    private final PostWriter postWriter;

    @Transactional
    public Long record(PostWriteCommand command, Consumer<Long> onPostCreated) {
        Long postId = postWriter.write(command);
        try {
            onPostCreated.accept(postId);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Failed to record published post", exception);
        }
        return postId;
    }
}
