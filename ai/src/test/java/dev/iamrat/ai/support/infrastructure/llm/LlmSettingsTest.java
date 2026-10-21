package dev.iamrat.ai.support.infrastructure.llm;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * application.yml·application-local.yml의 spring.ai.openai 설정이 Spring AI 자동 구성에서 기대대로 동작하는지 본다.
 * 설정 값은 그 두 파일과 같게 둔다.
 */
class LlmSettingsTest {

    private static final String COMPLETION = """
        {"id":"test","object":"chat.completion","created":1,"model":"chat-model",
         "choices":[{"index":0,"message":{"role":"assistant","content":"ok"},"finish_reason":"stop"}],
         "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
        """;

    private final Queue<Received> received = new ConcurrentLinkedQueue<>();
    private HttpServer server;

    @AfterEach
    void stopGateway() {
        server.stop(0);
    }

    @Test
    @DisplayName("api-key를 비우면 인증 헤더 없이, HTTP/1.1로 h2c 업그레이드 없이 지정한 모델을 부른다")
    void callsConfiguredModelOverPlainHttp11() throws IOException {
        gatewayAnswering(200, COMPLETION).run(context ->
            assertThat(context.getBean(ChatModel.class).call("test")).isEqualTo("ok"));

        Received request = received.remove();
        assertThat(request.protocol()).isEqualTo("HTTP/1.1");
        assertThat(request.upgrade()).isNull();
        assertThat(request.authorization()).isNull();
        assertThat(request.body()).contains("\"model\":\"chat-model\"");
    }

    @Test
    @DisplayName("reasoning-effort를 정하면 채팅 요청에 싣고, 정하지 않으면 보내지 않는다")
    void sendsReasoningEffortOnlyWhenConfigured() throws IOException {
        ApplicationContextRunner runner = gatewayAnswering(200, COMPLETION);

        runner.run(context -> context.getBean(ChatModel.class).call("test"));
        runner.withPropertyValues("spring.ai.openai.chat.reasoning-effort=none")
            .run(context -> context.getBean(ChatModel.class).call("test"));

        assertThat(received.remove().body()).doesNotContain("reasoning_effort");
        assertThat(received.remove().body()).contains("\"reasoning_effort\":\"none\"");
    }

    @Test
    @DisplayName("게이트웨이가 503을 돌려주면 다시 보내지 않고 한 번만 보낸 뒤 바로 실패한다")
    void doesNotRetryGatewayFailure() throws IOException {
        gatewayAnswering(503, "{\"detail\":\"llm gateway busy\"}").run(context -> {
            ChatModel chatModel = context.getBean(ChatModel.class);
            // SDK 기본값은 실패를 간격을 늘려 가며 다시 보낸다. 5초 안에 끝나지 않으면 재시도가 켜져 있다.
            assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                assertThatThrownBy(() -> chatModel.call("test")).isInstanceOf(RuntimeException.class));
        });

        assertThat(received).hasSize(1);
    }

    private ApplicationContextRunner gatewayAnswering(int status, String body) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            var headers = exchange.getRequestHeaders();
            received.add(new Received(exchange.getProtocol(), headers.getFirst("Upgrade"), headers.getFirst("Authorization"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(OpenAiChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
            .withPropertyValues(
                "spring.ai.openai.base-url=http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "spring.ai.openai.api-key=",
                "spring.ai.openai.max-retries=0",
                "spring.ai.openai.chat.model=chat-model");
    }

    private record Received(String protocol, String upgrade, String authorization, String body) {
    }
}
