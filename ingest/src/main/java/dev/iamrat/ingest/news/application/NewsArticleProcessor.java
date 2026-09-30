package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.LaunchNewsPostDraftCommand;
import dev.iamrat.core.board.post.LaunchNewsPostDraftGenerator;
import dev.iamrat.core.board.post.PostPublishOrigin;
import dev.iamrat.core.board.post.PostReferenceLinkReader;
import dev.iamrat.core.ingest.document.SourceDocumentCommand;
import dev.iamrat.ingest.document.application.DocumentIngestResult;
import dev.iamrat.ingest.document.application.IngestDocumentsUseCase;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NewsArticleProcessor {
    private final LaunchNewsPostDraftGenerator generator;
    private final LaunchNewsPostRecorder recorder;
    private final PostReferenceLinkReader references;
    private final IngestDocumentsUseCase documents;

    public LaunchNewsPublishResult publish(LaunchNewsCandidate article, Consumer<Long> checkpoint) {
        if (references.existsByCanonicalUrl(article.canonicalUrl())) {
            return new LaunchNewsPublishResult(article.keyword(), List.of(),
                List.of(new LaunchNewsSkip(article.canonicalUrl(), LaunchNewsSkipReason.DUPLICATE_ARTICLE)));
        }
        var draft = generator.generate(new LaunchNewsPostDraftCommand(article.keyword(), article.title(),
            article.description(), article.canonicalUrl(), article.sourceName(), article.publishedAtText()))
            .orElseThrow(() -> new IllegalStateException("뉴스 생성 또는 카테고리 검증에 실패했습니다"));
        Long postId = recorder.recordNews(draft, article, PostPublishOrigin.SYSTEM_BATCH, checkpoint);
        return new LaunchNewsPublishResult(article.keyword(), List.of(postId), List.of());
    }

    public DocumentIngestResult embed(LaunchNewsCandidate article) {
        String content = "제목: %s\n요약: %s\n원문: %s\n발행일: %s".formatted(
            article.title(), article.description(), article.canonicalUrl(), article.publishedAtText());
        return documents.ingest(List.of(new SourceDocumentCommand(content, "naver-news", Map.of(
            "type", "NEWS",
            "title", article.title(),
            "newsUrl", article.canonicalUrl(),
            "originalUrl", article.originalUrl(),
            "publishedAt", article.publishedAtText() == null ? "" : article.publishedAtText()
        ))));
    }
}
