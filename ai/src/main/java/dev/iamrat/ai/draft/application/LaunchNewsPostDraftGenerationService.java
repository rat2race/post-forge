package dev.iamrat.ai.draft.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.ai.support.application.AiSafetyGuard;
import dev.iamrat.ai.support.application.TextGenerationClient;
import dev.iamrat.ai.support.prompt.PromptResourceLoader;
import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.core.board.post.LaunchNewsPostDraft;
import dev.iamrat.core.board.post.LaunchNewsPostDraftCommand;
import dev.iamrat.core.board.post.LaunchNewsPostDraftGenerator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class LaunchNewsPostDraftGenerationService implements LaunchNewsPostDraftGenerator {

    private static final String LAUNCH_NEWS_DRAFT_SYSTEM_PROMPT_PATH = "prompts/launch-news-draft-system.md";

    private final TextGenerationClient textGenerationClient;
    private final PromptResourceLoader promptResourceLoader;
    private final AiSafetyGuard aiSafetyGuard;
    private final ObjectMapper objectMapper;

    @Override
    public Optional<LaunchNewsPostDraft> generate(LaunchNewsPostDraftCommand command) {
        if (aiSafetyGuard.shouldRefuse(securityInputs(command))) {
            return Optional.empty();
        }

        try {
            String output = normalize(aiSafetyGuard.sanitizeOutput(textGenerationClient.generateForPublishing(
                promptResourceLoader.load(LAUNCH_NEWS_DRAFT_SYSTEM_PROMPT_PATH),
                userPrompt(command)
            )));
            if (output == null || isRefusalMessage(output) || aiSafetyGuard.shouldRefuse(output)) {
                return Optional.empty();
            }
            return Optional.of(toDraft(parse(stripCodeFence(output))));
        } catch (RuntimeException ex) {
            log.warn("News draft generation failed. canonicalUrl={}", command.canonicalUrl(), ex);
            return Optional.empty();
        }
    }

    private GeneratedDraft parse(String json) {
        try {
            return objectMapper.readerFor(GeneratedDraft.class)
                .with(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .readValue(json);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid news draft JSON", ex);
        }
    }

    private LaunchNewsPostDraft toDraft(GeneratedDraft generated) {
        String title = safeRequired(generated.title(), "title");
        String content = safeRequired(generated.content(), "content");
        String summary = safeRequired(generated.summary(), "summary");
        if (generated.tags() == null || generated.tags().isEmpty()) {
            throw new IllegalArgumentException("tags must not be empty");
        }
        List<String> tags = generated.tags().stream()
            .map(tag -> safeRequired(tag, "tag"))
            .map(tag -> DraftText.abbreviate(tag, 50))
            .distinct()
            .toList();
        if (aiSafetyGuard.shouldRefuse(Stream.concat(Stream.of(title, content, summary), tags.stream())
            .toArray(String[]::new))) {
            throw new IllegalArgumentException("Unsafe generated draft");
        }
        if (generated.boardCategory() == null) {
            throw new IllegalArgumentException("boardCategory is required");
        }
        return new LaunchNewsPostDraft(
            DraftText.abbreviate(title, 100),
            DraftText.abbreviate(content, DraftText.MAX_CONTENT_LENGTH),
            DraftText.abbreviate(summary, 500),
            tags,
            generated.boardCategory()
        );
    }

    private String stripCodeFence(String output) {
        if (!(output.startsWith("```json\n") || output.startsWith("```\n")) || !output.endsWith("```")) {
            return output;
        }
        return output.substring(output.indexOf('\n') + 1, output.length() - 3).trim();
    }

    private boolean isRefusalMessage(String output) {
        String refusal = normalize(aiSafetyGuard.refusalMessage());
        return refusal != null && refusal.equals(output);
    }

    private String userPrompt(LaunchNewsPostDraftCommand command) {
        return """
            Current news article:
            Search topic: %s
            Source title: %s
            Source description: %s
            Source name: %s
            Published at: %s
            Canonical URL: %s
            """.formatted(
            valueOrDash(command.keyword()),
            valueOrDash(command.sourceTitle()),
            valueOrDash(command.sourceDescription()),
            valueOrDash(command.sourceName()),
            valueOrDash(command.publishedAt()),
            valueOrDash(command.canonicalUrl())
        );
    }

    private String[] securityInputs(LaunchNewsPostDraftCommand command) {
        return new String[] {
            command.keyword(),
            command.sourceTitle(),
            command.sourceDescription(),
            command.canonicalUrl(),
            command.sourceName()
        };
    }

    private String safeRequired(String value, String field) {
        String sanitized = normalize(aiSafetyGuard.sanitizeOutput(value));
        if (sanitized == null) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        if (isRefusalMessage(sanitized)) {
            throw new IllegalArgumentException("Unsafe " + field);
        }
        return sanitized;
    }

    private String valueOrDash(String value) {
        String normalized = normalize(value);
        return normalized == null ? "-" : normalized;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record GeneratedDraft(
        String title,
        String content,
        String summary,
        List<String> tags,
        BoardCategory boardCategory
    ) {
    }
}
