package dev.iamrat.ai.study.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.ai.support.application.TextGenerationClient;
import dev.iamrat.ai.support.prompt.PromptResourceLoader;
import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 학습 자료로 질문 초안을 만든다. 보낼 글자의 크기는 호출하는 쪽(study의 ExcerptPicker)이 정한다.
 * 근거 검증은 하지 않는다. 그 판단은 study 모듈이 결정적으로 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyAssistantService implements StudyAssistant {

    private static final String QUESTION_PROMPT_PATH = "prompts/study-question-system.md";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final TextGenerationClient textGenerationClient;
    private final PromptResourceLoader promptResourceLoader;

    @Override
    public List<QuestionDraft> draftQuestions(String content, int limit) {
        String response = textGenerationClient.generate(
            promptResourceLoader.render(QUESTION_PROMPT_PATH, Map.of("limit", String.valueOf(limit))),
            "[자료]\n" + content
        );
        return parseArray(response, node -> new QuestionDraft(
            text(node, "question"), text(node, "answer"), text(node, "evidence")));
    }

    /** 모델이 코드 블록이나 군말을 붙여도 처음 '['부터 마지막 ']'까지를 JSON 배열로 읽는다. */
    private static <T> List<T> parseArray(String response, Function<JsonNode, T> mapper) {
        if (response == null) {
            return List.of();
        }
        int start = response.indexOf('[');
        int end = response.lastIndexOf(']');
        if (start < 0 || end <= start) {
            return List.of();
        }
        try {
            JsonNode array = JSON.readTree(response.substring(start, end + 1));
            List<T> items = new ArrayList<>();
            for (JsonNode node : array) {
                T item = mapper.apply(node);
                if (item != null) {
                    items.add(item);
                }
            }
            return items;
        } catch (JsonProcessingException e) {
            log.warn("study assistant output is not a JSON array. reason={}", e.getOriginalMessage());
            return List.of();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || !value.isTextual() ? null : value.asText();
    }
}
