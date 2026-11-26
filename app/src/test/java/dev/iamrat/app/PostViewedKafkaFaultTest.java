package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.iamrat.auth.account.application.AccountCommandService;
import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.board.post.domain.Post;
import dev.iamrat.board.post.domain.PostRepository;
import dev.iamrat.board.view.infrastructure.kafka.PostViewedKafkaPublisher;
import dev.iamrat.board.view.infrastructure.kafka.PostViewedListener;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.BatchInterceptor;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

/**
 * 조회 이벤트 소비자가 DB를 커밋한 뒤 오프셋을 커밋하기 전에 죽으면 조회수가 어떻게 되는지 본다.
 *
 * <p>죽는 흉내: 배치 인터셉터의 {@code success()}에서 {@link Error}를 던진다. {@code success()}는 리스너가 돌아온 뒤,
 * 즉 {@code @Transactional} DB 커밋 뒤에 불린다. Spring Kafka는 {@code Error}를 치명적 오류로 보고 오프셋을 커밋하지 않은 채
 * 컨테이너를 멈춘다. 같은 그룹으로 다시 시작하면 커밋되지 않은 묶음을 다시 받는다.
 *
 * <p>실제 강제 종료(kill -9)와 같은 점: DB는 커밋됐고 오프셋은 아니며, 같은 그룹의 새 소비자가 그 묶음을 다시 받는다.
 * 다른 점: 소비자가 {@code close()}로 그룹을 떠나므로 세션 타임아웃(45초)을 기다리지 않고 바로 재할당된다. JVM과 발행자는 살아 있다.
 * 이 테스트는 매번 최악의 시점에 죽인다. 실제 종료가 그 시점에 걸리는 빈도는 알려 주지 않는다.
 *
 * <p>장애 경우는 {@code KAFKA_FAULT=true}일 때만 돈다.
 */
@Tag("integration")
@Testcontainers
@SpringBootTest(properties = {
    "spring.config.import=optional:classpath:application-monitoring.yml",
    "spring.kafka.listener.auto-startup=false"})
@ActiveProfiles("test")
class PostViewedKafkaFaultTest {

    private static final int N = 1_000;
    private static final TopicPartition PARTITION = new TopicPartition(PostViewedKafkaPublisher.TOPIC, 0);

    @Container
    private static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    private static Admin admin;

    @DynamicPropertySource
    static void kafka(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired
    private AccountCommandService accountCommandService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostViewedKafkaPublisher publisher;

    @Autowired
    private KafkaListenerEndpointRegistry registry;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void createTopic() throws Exception {
        admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()));
        admin.createTopics(List.of(new NewTopic(PARTITION.topic(), 1, (short) 1))).all().get();
    }

    @AfterAll
    static void closeAdmin() {
        admin.close();
    }

    @AfterEach
    void stopListener() {
        listener().stop();
    }

    @Test
    @DisplayName("장애가 없으면 발행한 조회 이벤트 수만큼 조회수가 오른다")
    void noFaultCountsEachEventOnce() throws Exception {
        long postId = newPost("nofault");
        long target = publishAll(postId);

        listener().start();
        awaitCommitted(target);

        assertThat(views(postId)).isEqualTo(N);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KAFKA_FAULT", matches = "true")
    @DisplayName("DB 커밋 뒤 오프셋 커밋 전에 죽으면 그 묶음을 한 번 더 센다")
    void crashAfterDbCommitCountsCrashedBatchTwice() throws Exception {
        ConcurrentMessageListenerContainer<String, String> container = listener();
        assertThat(container.isRunning()).as("자동 시작이 꺼져 있어야 인터셉터가 자식 컨테이너에 복사된다").isFalse();
        AtomicInteger crashedBatch = new AtomicInteger();
        container.setBatchInterceptor(new BatchInterceptor<>() {
            @Override
            public ConsumerRecords<String, String> intercept(ConsumerRecords<String, String> records, Consumer<String, String> consumer) {
                return records;
            }

            @Override
            public void success(ConsumerRecords<String, String> records, Consumer<String, String> consumer) {
                if (crashedBatch.compareAndSet(0, records.count())) {
                    throw new Error("simulated crash");
                }
            }
        });
        long postId = newPost("fault");
        long committedBefore = committed();
        long target = publishAll(postId);

        container.start();
        await().atMost(Duration.ofSeconds(30)).until(() -> !container.isRunning() && !container.isChildRunning());
        assertThat(crashedBatch.get()).as("죽는 흉내가 일어났다").isPositive();
        assertThat(committed()).as("오프셋은 커밋되지 않았다").isEqualTo(committedBefore);
        assertThat(views(postId)).as("DB는 죽은 묶음만큼 커밋됐다").isEqualTo(crashedBatch.get());

        container.setBatchInterceptor(null);
        container.start();
        awaitCommitted(target);

        long views = views(postId);
        System.out.printf("N=%d, crashedBatch=%d, views=%d%n", N, crashedBatch.get(), views);
        assertThat(views).isEqualTo(N + crashedBatch.get());
    }

    @SuppressWarnings("unchecked")
    private ConcurrentMessageListenerContainer<String, String> listener() {
        return (ConcurrentMessageListenerContainer<String, String>) registry.getListenerContainer(PostViewedListener.GROUP_ID);
    }

    private long newPost(String name) {
        Account account = accountCommandService.createGeneralAccount(name, "Kafka1234!", name + "@test.local", name);
        return postRepository.save(Post.general("조회수 " + name, "장애 주입", account.getId(), name)).getId();
    }

    private long publishAll(long postId) throws Exception {
        long target = endOffset() + N;
        for (int i = 0; i < N; i++) {
            publisher.publish(postId);
        }
        await().atMost(Duration.ofSeconds(30))
            .alias("발행자가 이벤트를 버리지 않고 모두 브로커에 올렸다")
            .until(() -> endOffset() == target);
        return target;
    }

    private void awaitCommitted(long target) {
        await().atMost(Duration.ofSeconds(60)).until(() -> committed() == target);
    }

    private long endOffset() throws Exception {
        return admin.listOffsets(Map.of(PARTITION, OffsetSpec.latest())).partitionResult(PARTITION).get().offset();
    }

    private long committed() throws Exception {
        OffsetAndMetadata offset = admin.listConsumerGroupOffsets(PostViewedListener.GROUP_ID)
            .partitionsToOffsetAndMetadata().get().get(PARTITION);
        return offset == null ? -1 : offset.offset();
    }

    private long views(long postId) {
        return jdbcTemplate.queryForObject("select views from posts where id = ?", Long.class, postId);
    }
}
