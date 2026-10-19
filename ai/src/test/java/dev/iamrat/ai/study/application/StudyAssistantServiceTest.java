package dev.iamrat.ai.study.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.ai.support.application.TextGenerationClient;
import dev.iamrat.ai.support.prompt.PromptResourceLoader;
import dev.iamrat.core.study.QuestionDraft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StudyAssistantServiceTest {

    private final FakeTextGenerationClient model = new FakeTextGenerationClient();
    private final StudyAssistantService assistant = new StudyAssistantService(model, new PromptResourceLoader());

    @Test
    @DisplayName("모델이 코드 블록과 군말을 덧붙여도 JSON 배열의 질문·정답·근거만 꺼낸다")
    void extractsDraftsFromNoisyOutput() {
        model.response = """
            네, 문제를 만들었습니다.
            ```json
            [{"question": "문장마다 무엇을 새로 쓰나요?", "answer": "스냅샷", "evidence": "문장마다 새 스냅샷을 쓴다", "level": 2}]
            ```
            """;

        assertThat(assistant.draftQuestions("자료", 3))
            .containsExactly(new QuestionDraft("문장마다 무엇을 새로 쓰나요?", "스냅샷", "문장마다 새 스냅샷을 쓴다"));
    }

    @Test
    @DisplayName("모델 응답이 없거나 JSON이 아니면 빈 목록을 돌려준다")
    void returnsEmptyOnMissingOrBrokenOutput() {
        model.response = null;
        assertThat(assistant.draftQuestions("자료", 3)).isEmpty();

        model.response = "[{\"question\": \"끊긴 응답";
        assertThat(assistant.draftQuestions("자료", 3)).isEmpty();
    }

    @Test
    @DisplayName("자료를 줄이는 일은 study가 맡으므로 받은 글자를 그대로 보낸다")
    void sendsContentAsGiven() {
        model.response = "[]";
        String content = "가".repeat(6_000);

        assistant.draftQuestions(content, 3);

        assertThat(model.lastUserPrompt).isEqualTo("[자료]\n" + content);
    }

    private static class FakeTextGenerationClient implements TextGenerationClient {

        String response;
        String lastUserPrompt;

        @Override
        public String generate(String systemPrompt, String userPrompt) {
            lastUserPrompt = userPrompt;
            return response;
        }
    }
}
