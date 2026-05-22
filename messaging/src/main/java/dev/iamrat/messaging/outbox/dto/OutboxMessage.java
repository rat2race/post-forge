package dev.iamrat.messaging.outbox.dto;

import dev.iamrat.messaging.outbox.entity.OutboxEvent;
import java.time.Instant;

public record OutboxMessage(
    Long id,
    String eventId,
    String eventType,
    String aggregateType,
    String aggregateId,
    String payload,
    Instant occurredAt
) {
    public static OutboxMessage from(OutboxEvent event) {
        return new OutboxMessage(
            event.getId(),
            event.getEventId(),
            event.getEventType(),
            event.getAggregateType(),
            event.getAggregateId(),
            event.getPayload(),
            event.getOccurredAt()
        );
    }
}
