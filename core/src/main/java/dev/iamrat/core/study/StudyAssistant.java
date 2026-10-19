package dev.iamrat.core.study;

import java.util.List;

/**
 * 학습 문제 초안을 만드는 LLM. 묻기만 하고 채점하지 않는다.
 * 실패하면 빈 목록을 돌려주고, 근거 검증은 호출하는 쪽이 맡는다.
 */
public interface StudyAssistant {

    List<QuestionDraft> draftQuestions(String content, int limit);
}
