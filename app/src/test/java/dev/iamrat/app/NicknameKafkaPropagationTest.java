package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockingDetails;

import dev.iamrat.auth.account.application.AccountCommandService;
import dev.iamrat.auth.account.infrastructure.kafka.NicknameChangedPublisher;
import dev.iamrat.board.comment.application.CommentCommandService;
import dev.iamrat.board.comment.domain.CommentRepository;
import dev.iamrat.board.post.application.PostCommandService;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

/**
 * 닉네임 복사본이 Kafka로 따라 바뀌는지 본다(ADR-018).
 * 장애 주입 케이스는 KAFKA_FAULT=true일 때만 돈다. 지금 구현의 결함을 드러내는 것이 목적이라 실패할 수 있다.
 */
@Tag("integration")
@Testcontainers
@SpringBootTest(properties = "spring.config.import=optional:classpath:application-monitoring.yml")
@ActiveProfiles("test")
class NicknameKafkaPropagationTest {

    @Container
    private static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    private AccountCommandService accountCommandService;

    @Autowired
    private PostCommandService postCommandService;

    @Autowired
    private CommentCommandService commentCommandService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private NicknameChangedPublisher publisher;

    @MockitoSpyBean
    private CommentRepository commentRepository;

    @Test
    @DisplayName("닉네임을 바꾸면 글·댓글 복사본이 따라 바뀐다")
    void copiesFollowNickname() {
        String tag = tag();
        Long accountId = writer(tag);

        accountCommandService.updateNickname(accountId, "b" + tag);

        awaitCopies(accountId, "b" + tag);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KAFKA_FAULT", matches = "true")
    @DisplayName("장애 1: 커밋 뒤 보내기가 실패해도 복사본이 따라 바뀌는가")
    void copiesFollowWhenSendFailsAfterCommit() {
        String tag = tag();
        Long accountId = writer(tag);
        doThrow(new IllegalStateException("주입한 보내기 실패")).when(publisher).on(any());

        accountCommandService.updateNickname(accountId, "b" + tag);

        assertThat(accountNickname(accountId)).isEqualTo("b" + tag);
        awaitCopies(accountId, "b" + tag);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KAFKA_FAULT", matches = "true")
    @DisplayName("장애 2: A→B→C로 연달아 바꾸면 복사본은 C인가")
    void copiesEndAtLastOfRapidChanges() {
        String tag = tag();
        Long accountId = writer(tag);

        for (String prefix : List.of("b", "c", "d")) {
            accountCommandService.updateNickname(accountId, prefix + tag);
        }

        awaitCopies(accountId, "d" + tag);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KAFKA_FAULT", matches = "true")
    @DisplayName("장애 3: 처리 중 실패한 메시지를 다시 받으면 복사본이 바뀌는가")
    void copiesFollowAfterRedelivery() {
        String tag = tag();
        Long accountId = writer(tag);
        Answer<?> real = mockingDetails(commentRepository).getMockCreationSettings().getDefaultAnswer();
        AtomicBoolean failed = new AtomicBoolean();
        doAnswer(invocation -> {
            if (accountId.equals(invocation.getArgument(0)) && failed.compareAndSet(false, true)) {
                throw new IllegalStateException("주입한 처리 실패");
            }
            return real.answer(invocation);
        }).when(commentRepository).updateNickname(anyLong(), anyString());

        accountCommandService.updateNickname(accountId, "b" + tag);

        awaitCopies(accountId, "b" + tag);
        assertThat(failed).isTrue();
    }

    private static String tag() {
        return Long.toString(System.nanoTime(), 36);
    }

    private Long writer(String tag) {
        Long accountId = accountCommandService
            .createGeneralAccount("k" + tag, "Kafka1234!", tag + "@test.local", "a" + tag)
            .getId();
        Long postId = postCommandService.savePost("제목", "본문", List.of(), accountId).id();
        commentCommandService.saveComment(postId, null, "댓글", accountId);
        return accountId;
    }

    private String accountNickname(Long accountId) {
        return jdbcTemplate.queryForObject("SELECT nickname FROM accounts WHERE id = ?", String.class, accountId);
    }

    // 맞는 값을 잠깐 지나쳤다가 다른 값으로 덮이는 경우를 거르려고 2초 동안 유지되는지 본다.
    private void awaitCopies(Long accountId, String nickname) {
        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(20)).untilAsserted(() ->
            assertThat(jdbcTemplate.queryForList(
                "SELECT 'post:' || nickname FROM posts WHERE account_id = ?"
                    + " UNION ALL SELECT 'comment:' || nickname FROM comments WHERE account_id = ?",
                String.class, accountId, accountId))
                .containsExactlyInAnyOrder("post:" + nickname, "comment:" + nickname));
    }
}
