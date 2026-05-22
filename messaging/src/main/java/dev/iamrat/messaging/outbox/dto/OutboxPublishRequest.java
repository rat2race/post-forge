package dev.iamrat.messaging.outbox.dto;

public record OutboxPublishRequest(
    String eventType,
    String aggregateType,
    String aggregateId,
    Object payload
) {
    public OutboxPublishRequest {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (payload == null) {
            throw new IllegalArgumentException("payload must not be null");
        }
    }
}
