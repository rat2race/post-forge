package dev.iamrat.messaging.outbox.service;

import dev.iamrat.messaging.outbox.dto.OutboxMessage;

public interface OutboxMessageDispatcher {

    boolean supports(String eventType);

    void dispatch(OutboxMessage message);
}
