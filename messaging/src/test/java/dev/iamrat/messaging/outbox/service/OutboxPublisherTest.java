package dev.iamrat.messaging.outbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.messaging.outbox.entity.OutboxEvent;
import dev.iamrat.messaging.outbox.entity.OutboxStatus;
import dev.iamrat.messaging.outbox.repository.OutboxEventRepository;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private OutboxPublisher outboxPublisher;

    @BeforeEach
    void setUp() {
        outboxPublisher = new OutboxPublisher(outboxEventRepository, new ObjectMapper());
    }

    @Test
    @DisplayName("publish는 payload를 JSON으로 직렬화해 PENDING outbox 이벤트로 저장한다")
    void publish_savesPendingOutboxEvent() {
        given(outboxEventRepository.save(any(OutboxEvent.class)))
            .willAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent saved = outboxPublisher.publish(
            "CommentCreated",
            "comment",
            "42",
            Map.of("commentId", 42L, "postId", 7L)
        );

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());

        OutboxEvent event = captor.getValue();
        assertThat(saved).isSameAs(event);
        assertThat(event.getEventType()).isEqualTo("CommentCreated");
        assertThat(event.getAggregateType()).isEqualTo("comment");
        assertThat(event.getAggregateId()).isEqualTo("42");
        assertThat(event.getPayload()).contains("\"commentId\":42");
        assertThat(event.getPayload()).contains("\"postId\":7");
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
    }
}
