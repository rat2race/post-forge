package dev.iamrat.ingest.news.application;

import dev.iamrat.core.board.post.BoardCategory;
import dev.iamrat.source.news.application.NewsSourceItem;
import java.time.LocalDate;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

public record LaunchNewsCandidate(
    String keyword,
    NewsSourceItem item,
    String canonicalUrl,
    String originalUrl,
    String sourceName,
    LocalDateTime publishedAt,
    BoardCategory category
) {
    private static final Set<String> TRACKING_PARAM_NAMES = Set.of("utm", "ntype", "sid", "fbclid", "gclid");

    public static LaunchNewsCandidate from(String query, NewsSourceItem item, BoardCategory category, Clock clock) {
        String originalUrl = firstNonBlank(item.originalLink(), item.link());
        String canonicalUrl = canonicalize(originalUrl);
        return new LaunchNewsCandidate(query, item, canonicalUrl, originalUrl,
            host(canonicalUrl), parsePublishedAt(item.publishedAt(), clock), category);
    }

    public String title() {
        return item.title();
    }

    public String description() {
        return item.description();
    }

    public String publishedAtText() {
        return item.publishedAt();
    }

    public LocalDate publishedDate(LocalDate fallback) {
        return publishedAt == null ? fallback : publishedAt.toLocalDate();
    }

    private static LocalDateTime parsePublishedAt(String value, Clock clock) {
        String normalized = firstNonBlank(value, null);
        if (normalized == null) {
            return null;
        }
        try {
            return ZonedDateTime.parse(normalized, DateTimeFormatter.RFC_1123_DATE_TIME)
                .withZoneSameInstant(clock.getZone())
                .toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String canonicalize(String url) {
        String normalized = url == null ? "" : url.trim();
        try {
            URI uri = URI.create(normalized);
            URI canonical = new URI(
                uri.getScheme() == null ? "https" : uri.getScheme().toLowerCase(Locale.ROOT),
                uri.getAuthority() == null ? null : uri.getAuthority().toLowerCase(Locale.ROOT),
                trimTrailingSlash(uri.getPath()),
                null,
                null
            );
            String query = stripTrackingParams(uri.getRawQuery());
            return query == null ? canonical.toString() : canonical + "?" + query;
        } catch (Exception ignored) {
            int queryStart = normalized.indexOf('?');
            if (queryStart < 0) {
                return normalized;
            }
            String path = normalized.substring(0, queryStart);
            String query = stripTrackingParams(normalized.substring(queryStart + 1));
            return query == null ? path : path + "?" + query;
        }
    }

    private static String stripTrackingParams(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return null;
        }
        String kept = Arrays.stream(rawQuery.split("&"))
            .filter(parameter -> !isTrackingParam(parameter))
            .sorted()
            .collect(Collectors.joining("&"));
        return kept.isBlank() ? null : kept;
    }

    private static boolean isTrackingParam(String parameter) {
        String name = parameter.split("=", 2)[0].toLowerCase(Locale.ROOT);
        return name.startsWith("utm_") || TRACKING_PARAM_NAMES.contains(name);
    }

    private static String host(String url) {
        int queryStart = url.indexOf('?');
        String withoutQuery = queryStart >= 0 ? url.substring(0, queryStart) : url;
        try {
            String host = URI.create(withoutQuery).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    private static String trimTrailingSlash(String path) {
        if (path == null || path.isBlank() || "/".equals(path)) {
            return "";
        }
        return path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        return second == null || second.isBlank() ? null : second.trim();
    }

}
