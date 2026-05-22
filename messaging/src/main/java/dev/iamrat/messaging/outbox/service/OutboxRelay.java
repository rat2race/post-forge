package dev.iamrat.messaging.outbox.service;

import dev.iamrat.messaging.outbox.dto.OutboxMessage;
import dev.iamrat.messaging.outbox.entity.OutboxEvent;
import dev.iamrat.messaging.outbox.entity.OutboxStatus;
import dev.iamrat.messaging.outbox.repository.OutboxEventRepository;
import dev.iamrat.messaging.outbox.support.OutboxProperties;
import java.time.Instant;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
public class OutboxRelay {

    private final OutboxEventRepository outboxEventRepository;
    private final List<OutboxMessageDispatcher> dispatchers;
    private final OutboxProperties outboxProperties;
    private final TransactionTemplate transactionTemplate;

    public OutboxRelay(
        OutboxEventRepository outboxEventRepository,
        List<OutboxMessageDispatcher> dispatchers,
        OutboxProperties outboxProperties,
        PlatformTransactionManager transactionManager
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.dispatchers = dispatchers;
        this.outboxProperties = outboxProperties;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public int relayPending() {
        if (!outboxProperties.isRelayEnabled() || dispatchers.isEmpty()) {
            return 0;
        }

        List<Long> eventIds = claimPendingEventIds();
        int publishedCount = 0;
        for (Long eventId : eventIds) {
            if (dispatch(eventId)) {
                publishedCount++;
            }
        }
        return publishedCount;
    }

    private List<Long> claimPendingEventIds() {
        return transactionTemplate.execute(status -> {
            List<OutboxEvent> events = outboxEventRepository.findClaimableForUpdate(
                outboxProperties.getBatchSize(),
                outboxProperties.getMaxRetries()
            );
            Instant now = Instant.now();
            events.forEach(event -> event.markProcessing(now));
            return events.stream()
                .map(OutboxEvent::getId)
                .toList();
        });
    }

    private boolean dispatch(Long eventId) {
        OutboxMessage message = loadProcessingMessage(eventId);
        if (message == null) {
            return false;
        }

        try {
            dispatchMessage(message);
            markPublished(eventId);
            return true;
        } catch (RuntimeException e) {
            markFailed(eventId, e);
            return false;
        }
    }

    private OutboxMessage loadProcessingMessage(Long eventId) {
        return transactionTemplate.execute(status -> outboxEventRepository.findById(eventId)
            .filter(event -> event.getStatus() == OutboxStatus.PROCESSING)
            .map(OutboxMessage::from)
            .orElse(null));
    }

    private void dispatchMessage(OutboxMessage message) {
        List<OutboxMessageDispatcher> supportedDispatchers = dispatchers.stream()
            .filter(dispatcher -> dispatcher.supports(message.eventType()))
            .toList();

        if (supportedDispatchers.isEmpty()) {
            throw new IllegalStateException("No dispatcher supports event type: " + message.eventType());
        }

        for (OutboxMessageDispatcher dispatcher : supportedDispatchers) {
            dispatcher.dispatch(message);
        }
    }

    private void markPublished(Long eventId) {
        transactionTemplate.executeWithoutResult(status -> outboxEventRepository.findById(eventId)
            .ifPresent(event -> event.markPublished(Instant.now())));
    }

    private void markFailed(Long eventId, RuntimeException cause) {
        transactionTemplate.executeWithoutResult(status -> outboxEventRepository.findById(eventId)
            .ifPresent(event -> event.markFailed(
                cause.getMessage(),
                Instant.now(),
                outboxProperties.getRetryBackoff()
            )));
        log.warn("Outbox event dispatch failed. eventId={}", eventId, cause);
    }
}
