package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.LaunchNewsPostDraft;
import dev.iamrat.core.board.post.LaunchNewsPostDraftCommand;
import dev.iamrat.core.board.post.LaunchNewsPostDraftGenerator;
import dev.iamrat.core.board.post.PostReferenceLinkReader;
import dev.iamrat.source.news.application.NewsSourceItem;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PublishLaunchNewsUseCase {

    private static final List<String> DEFAULT_TOPICS = List.of("신제품", "출시", "공개", "사전예약");
    private final IngestProductNewsUseCase ingestProductNewsUseCase;
    private final LaunchNewsEligibilityPolicy launchNewsEligibilityPolicy;
    private final LaunchNewsPostDraftGenerator draftGenerator;
    private final PostReferenceLinkReader referenceLinkReader;
    private final LaunchNewsPostRecorder launchNewsPostRecorder;
    private final Clock clock;

    public LaunchNewsPublishResult publish(LaunchNewsPublishCommand command) {
        return publish(command, ignored -> {});
    }

    public LaunchNewsPublishResult publish(LaunchNewsPublishCommand command, Consumer<Long> onPostCreated) {
        List<LaunchNewsCandidate> candidates = collectCandidates(command);
        List<Long> createdPostIds = new ArrayList<>();
        List<LaunchNewsSkip> skips = new ArrayList<>();
        Set<String> seenCanonicalUrls = new HashSet<>();
        Map<DailyCapKey, Long> dailyCounts = new HashMap<>();

        for (LaunchNewsCandidate candidate : candidates) {
            if (!seenCanonicalUrls.add(candidate.canonicalUrl())) {
                skips.add(skip(candidate, LaunchNewsSkipReason.DUPLICATE_ARTICLE));
                continue;
            }
            if (referenceLinkReader.existsByCanonicalUrl(candidate.canonicalUrl())) {
                skips.add(skip(candidate, LaunchNewsSkipReason.DUPLICATE_ARTICLE));
                continue;
            }

            var gateDecision = launchNewsEligibilityPolicy.evaluate(candidate);
            if (gateDecision.isPresent()) {
                skips.add(skip(candidate, gateDecision.get()));
                continue;
            }

            if (dailyCapExceeded(candidate, command.dailyCap(), dailyCounts)) {
                skips.add(skip(candidate, LaunchNewsSkipReason.DAILY_CAP_EXCEEDED));
                continue;
            }

            LaunchNewsPostDraft draft = draftGenerator.generate(toDraftCommand(candidate))
                .orElse(null);
            if (draft == null) {
                skips.add(skip(candidate, LaunchNewsSkipReason.AI_GENERATION_FAILED));
                continue;
            }

            try {
                Long postId = launchNewsPostRecorder.record(draft, candidate, command.publishOrigin(), onPostCreated);
                incrementDailyCount(candidate, dailyCounts);
                createdPostIds.add(postId);
            } catch (DataIntegrityViolationException ignored) {
                skips.add(skip(candidate, LaunchNewsSkipReason.DUPLICATE_ARTICLE));
            }
        }

        return new LaunchNewsPublishResult(
            command.keyword(),
            createdPostIds,
            skips
        );
    }

    private List<LaunchNewsCandidate> collectCandidates(LaunchNewsPublishCommand command) {
        List<String> topics = command.topics().isEmpty() ? DEFAULT_TOPICS : command.topics();
        return ingestProductNewsUseCase.collectAndIngest(command.keyword(), command.displayCount(), topics)
            .items()
            .stream()
            .map(item -> toCandidate(command, item))
            .toList();
    }

    private LaunchNewsCandidate toCandidate(LaunchNewsPublishCommand command, NewsSourceItem item) {
        return LaunchNewsCandidate.from(command.keyword(), item, command.category(), clock);
    }

    private boolean dailyCapExceeded(
        LaunchNewsCandidate candidate,
        int dailyCap,
        Map<DailyCapKey, Long> dailyCounts
    ) {
        DailyCapKey key = dailyCapKey(candidate);
        long count = dailyCounts.computeIfAbsent(key, ignored -> referenceLinkReader.countByKeywordOnDate(
            key.keyword(),
            key.publishedDate()
        ));
        return count >= dailyCap;
    }

    private void incrementDailyCount(LaunchNewsCandidate candidate, Map<DailyCapKey, Long> dailyCounts) {
        DailyCapKey key = dailyCapKey(candidate);
        dailyCounts.compute(key, (ignored, count) -> count == null ? 1L : count + 1L);
    }

    private DailyCapKey dailyCapKey(LaunchNewsCandidate candidate) {
        LocalDate fallback = LocalDate.now(clock);
        return new DailyCapKey(
            candidate.keyword().toLowerCase(Locale.ROOT),
            candidate.publishedDate(fallback)
        );
    }

    private LaunchNewsPostDraftCommand toDraftCommand(LaunchNewsCandidate candidate) {
        return new LaunchNewsPostDraftCommand(
            candidate.keyword(),
            candidate.title(),
            candidate.description(),
            candidate.canonicalUrl(),
            candidate.sourceName(),
            candidate.publishedAtText()
        );
    }

    private LaunchNewsSkip skip(LaunchNewsCandidate candidate, LaunchNewsSkipReason reason) {
        return new LaunchNewsSkip(candidate.canonicalUrl(), reason);
    }

    private record DailyCapKey(String keyword, LocalDate publishedDate) {
    }
}
