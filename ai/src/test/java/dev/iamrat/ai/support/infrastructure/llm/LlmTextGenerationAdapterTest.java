package dev.iamrat.ai.support.infrastructure.llm;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

class LlmTextGenerationAdapterTest {

    private final FakeChatModel chatModel = new FakeChatModel();
    private final LlmTextGenerationAdapter adapter = new LlmTextGenerationAdapter(chatModel);

    @Test
    @DisplayName("시스템과 사용자 프롬프트를 ChatModel Prompt로 변환해 ChatModel을 호출한다")
    void generate_buildsChatModelPrompt() {
        String response = adapter.generate("system", "user");

        assertThat(response).isEqualTo("응답");

        Prompt prompt = chatModel.lastPrompt;

        assertThat(prompt.getInstructions()).hasSize(2);
        assertThat(prompt.getInstructions().getFirst()).isInstanceOf(SystemMessage.class);
        assertThat(((SystemMessage) prompt.getInstructions().getFirst()).getText()).isEqualTo("system");
        assertThat(prompt.getInstructions().get(1)).isInstanceOf(UserMessage.class);
        assertThat(((UserMessage) prompt.getInstructions().get(1)).getText()).isEqualTo("user");
    }

    @Test
    @DisplayName("LLM 호출이 실패하면 null을 반환한다")
    void generate_whenLlmUnavailable_returnsNull() {
        chatModel.failure = new IllegalStateException("quota");

        assertThat(adapter.generate("system", "user")).isNull();
    }

    private static class FakeChatModel implements ChatModel {

        Prompt lastPrompt;
        RuntimeException failure;

        @Override
        public ChatResponse call(Prompt prompt) {
            lastPrompt = prompt;
            if (failure != null) {
                throw failure;
            }
            return new ChatResponse(List.of(new Generation(new AssistantMessage("응답"))));
        }
    }
}
