package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.core.board.post.LaunchNewsPostDraft;
import dev.iamrat.core.board.post.PostCategory;
import dev.iamrat.core.board.post.PostPublishOrigin;
import dev.iamrat.core.board.post.PostReferenceLinkCommand;
import dev.iamrat.core.board.post.PostReferenceLinkWriter;
import dev.iamrat.core.board.post.PostReferenceProvider;
import dev.iamrat.core.board.post.PostWriteCommand;
import dev.iamrat.core.board.post.PostWriter;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class LaunchNewsPostRecorder {

    private static final Long SYSTEM_ACCOUNT_ID = 0L;
    private static final String SYSTEM_NICKNAME = "PostForge News Bot";
    private final PostWriter postWriter;
    private final PostReferenceLinkWriter referenceLinkWriter;
    private final Clock clock;

    @Transactional
    public Long record(LaunchNewsPostDraft draft, LaunchNewsCandidate candidate, PostPublishOrigin publishOrigin) {
        return record(draft, candidate, publishOrigin, ignored -> {});
    }

    @Transactional
    public Long record(LaunchNewsPostDraft draft, LaunchNewsCandidate candidate, PostPublishOrigin publishOrigin,
                       Consumer<Long> onPostCreated) {
        return persist(
            draft, candidate, PostCategory.PRODUCT_LAUNCH_NEWS, candidate.category(), publishOrigin, onPostCreated
        );
    }

    @Transactional
    public Long recordNews(LaunchNewsPostDraft draft, LaunchNewsCandidate candidate, PostPublishOrigin publishOrigin,
                           Consumer<Long> checkpoint) {
        return persist(draft, candidate, PostCategory.NEWS, draft.boardCategory(), publishOrigin, checkpoint);
    }

    private Long persist(
        LaunchNewsPostDraft draft,
        LaunchNewsCandidate candidate,
        PostCategory postCategory,
        BoardCategory boardCategory,
        PostPublishOrigin publishOrigin,
        Consumer<Long> checkpoint
    ) {
        Long postId = postWriter.write(new PostWriteCommand(
            draft.title(),
            draft.content(),
            draft.summary(),
            draft.tags(),
            SYSTEM_ACCOUNT_ID,
            SYSTEM_NICKNAME,
            postCategory,
            boardCategory,
            publishOrigin
        ));
        referenceLinkWriter.write(toReferenceCommand(postId, candidate, publishOrigin));
        try {
            checkpoint.accept(postId);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Failed to record published post", exception);
        }
        return postId;
    }

    private PostReferenceLinkCommand toReferenceCommand(
        Long postId,
        LaunchNewsCandidate candidate,
        PostPublishOrigin publishOrigin
    ) {
        return new PostReferenceLinkCommand(
            postId,
            candidate.keyword(),
            PostReferenceProvider.NAVER_NEWS,
            candidate.canonicalUrl(),
            candidate.originalUrl(),
            candidate.sourceName(),
            referencePublishedAt(candidate),
            candidate.title(),
            publishOrigin
        );
    }

    private LocalDateTime referencePublishedAt(LaunchNewsCandidate candidate) {
        return candidate.publishedAt() == null ? LocalDateTime.now(clock) : candidate.publishedAt();
    }
}
