package dev.iamrat.board.view.infrastructure.kafka;

import dev.iamrat.board.view.application.PostViewed;
import dev.iamrat.board.view.application.ViewCountService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * 한 번 poll한 묶음을 받아 DB에 더하고, 리스너가 돌아온 뒤 컨테이너가 오프셋을 커밋한다(기본 AckMode BATCH).
 * DB 커밋과 오프셋 커밋 사이에 죽으면 그 묶음을 다시 받는다(at-least-once). 다시 받은 이벤트는 DB에 함께 저장한 오프셋으로 거른다.
 */
@Component
@RequiredArgsConstructor
public class PostViewedListener {

    public static final String GROUP_ID = "board-view-count";

    private final ViewCountService viewCountService;

    @KafkaListener(
        id = GROUP_ID,
        topics = PostViewedKafkaPublisher.TOPIC,
        batch = "true",
        properties = {
            "auto.offset.reset=earliest",
            "key.deserializer=org.apache.kafka.common.serialization.StringDeserializer",
            "value.deserializer=org.apache.kafka.common.serialization.StringDeserializer"
        }
    )
    public void consume(List<ConsumerRecord<String, String>> records) {
        viewCountService.addViews(records.stream()
            .map(record -> new PostViewed(record.partition(), record.offset(), Long.parseLong(record.value())))
            .toList());
    }
}
