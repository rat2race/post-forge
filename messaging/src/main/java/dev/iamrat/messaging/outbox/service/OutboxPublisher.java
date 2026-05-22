package dev.iamrat.messaging.outbox.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.messaging.outbox.dto.OutboxPublishRequest;
import dev.iamrat.messaging.outbox.entity.OutboxEvent;
import dev.iamrat.messaging.outbox.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxEvent publish(String eventType, String aggregateType, String aggregateId, Object payload) {
        return publish(new OutboxPublishRequest(eventType, aggregateType, aggregateId, payload));
    }

    public OutboxEvent publish(OutboxPublishRequest request) {
        String payload = serialize(request.payload());
        OutboxEvent event = OutboxEvent.pending(
            request.eventType(),
            request.aggregateType(),
            request.aggregateId(),
            payload
        );
        return outboxEventRepository.save(event);
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Outbox payload must be JSON serializable", e);
        }
    }
}
