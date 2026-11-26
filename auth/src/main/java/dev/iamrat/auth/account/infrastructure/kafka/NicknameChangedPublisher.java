package dev.iamrat.auth.account.infrastructure.kafka;

import dev.iamrat.core.account.NicknameChanged;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

@Component
public class NicknameChangedPublisher {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    // 브로커가 없으면 send가 메타데이터를 기다리며 요청 스레드를 막는다(기본 60초). 1초에서 끊는다.
    public NicknameChangedPublisher(ProducerFactory<String, String> producerFactory, ObjectMapper objectMapper) {
        this.kafkaTemplate = new KafkaTemplate<>(producerFactory, Map.of(
            ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
            ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
            ProducerConfig.MAX_BLOCK_MS_CONFIG, 1_000));
        this.objectMapper = objectMapper;
    }

    // 커밋 뒤에 보내므로, 보내기가 실패하거나 그 사이 프로세스가 죽으면 복사본은 옛 닉네임으로 남는다(ADR-018).
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(NicknameChanged event) {
        kafkaTemplate.send(NicknameChanged.TOPIC, event.accountId().toString(), objectMapper.writeValueAsString(event));
    }

    @PreDestroy
    void close() {
        kafkaTemplate.destroy();
    }
}
