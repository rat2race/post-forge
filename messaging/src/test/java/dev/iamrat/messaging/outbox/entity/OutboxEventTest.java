package dev.iamrat.messaging.outbox.entity;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxEventTest {

    @Test
    @DisplayName("pending 이벤트는 발행 대기 상태와 재시도 기준 시간을 가진다")
    void pending_initializesPublishableState() {
        OutboxEvent event = OutboxEvent.pending(
            "CommentCreated",
            "comment",
            "10",
            "{\"commentId\":10}"
        );

        assertThat(event.getEventId()).isNotBlank();
        assertThat(event.getEventType()).isEqualTo("CommentCreated");
        assertThat(event.getAggregateType()).isEqualTo("comment");
        assertThat(event.getAggregateId()).isEqualTo("10");
        assertThat(event.getPayload()).contains("commentId");
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getRetryCount()).isZero();
        assertThat(event.getAvailableAt()).isNotNull();
        assertThat(event.getOccurredAt()).isNotNull();
    }

    @Test
    @DisplayName("처리 실패 시 retry count를 증가시키고 backoff 이후 재처리 가능 상태로 둔다")
    void markFailed_schedulesRetry() {
        OutboxEvent event = OutboxEvent.pending(
            "CollectedItemCreated",
            "collected_item",
            "33",
            "{\"itemId\":33}"
        );
        Instant failedAt = Instant.parse("2026-05-20T01:00:00Z");

        event.markProcessing(failedAt);
        event.markFailed("smtp timeout", failedAt, Duration.ofSeconds(30));

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getAvailableAt()).isEqualTo(failedAt.plusSeconds(30));
        assertThat(event.getLastError()).isEqualTo("smtp timeout");
    }

    @Test
    @DisplayName("발행 성공 시 published 상태와 시간을 기록하고 이전 오류를 지운다")
    void markPublished_recordsSuccess() {
        OutboxEvent event = OutboxEvent.pending(
            "PostCreated",
            "post",
            "1",
            "{\"postId\":1}"
        );
        Instant failedAt = Instant.parse("2026-05-20T01:00:00Z");
        Instant publishedAt = Instant.parse("2026-05-20T01:01:00Z");

        event.markFailed("temporary failure", failedAt, Duration.ofSeconds(10));
        event.markPublished(publishedAt);

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isEqualTo(publishedAt);
        assertThat(event.getLastError()).isNull();
    }

    @Test
    @DisplayName("event type과 payload는 비어 있을 수 없다")
    void pending_rejectsBlankRequiredFields() {
        assertThatThrownBy(() -> OutboxEvent.pending("", "post", "1", "{}"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("eventType");

        assertThatThrownBy(() -> OutboxEvent.pending("PostCreated", "post", "1", " "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("payload");
    }
}
