package dev.iamrat.board.view.infrastructure.kafka;

import dev.iamrat.board.view.application.PostViewedPublisher;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.stereotype.Component;

/**
 * 조회 이벤트를 글 id를 키로 보낸다. 같은 글은 같은 파티션에 들어간다.
 * 브로커가 없으면 메타데이터를 기다리느라 send가 막히는데, 그 시간을 1초로 줄이고 실패는 로그만 남긴다.
 * 템플릿을 빈으로 만들지 않는다. KafkaTemplate 빈이 하나라도 있으면 Boot가 기본 템플릿을 만들지 않는다.
 */
@Slf4j
@Component
public class PostViewedKafkaPublisher implements PostViewedPublisher, DisposableBean {

    public static final String TOPIC = "post-viewed";
    private static final int MAX_BLOCK_MS = 1_000;

    private final KafkaTemplate<String, String> kafkaTemplate;

    public PostViewedKafkaPublisher(ProducerFactory<String, String> producerFactory) {
        this.kafkaTemplate = new KafkaTemplate<>(producerFactory, Map.of(
            ProducerConfig.MAX_BLOCK_MS_CONFIG, MAX_BLOCK_MS,
            ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
            ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class
        ));
    }

    @Override
    public void publish(Long postId) {
        String key = postId.toString();
        try {
            kafkaTemplate.send(TOPIC, key, key).whenComplete((result, e) -> {
                if (e != null) {
                    log.warn("조회 이벤트 전송 실패: postId={}", postId, e);
                }
            });
        } catch (RuntimeException e) {
            log.warn("조회 이벤트 전송 건너뜀(Kafka 장애): postId={}", postId, e);
        }
    }

    @Override
    public void destroy() {
        kafkaTemplate.destroy();
    }
}
