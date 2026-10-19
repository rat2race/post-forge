package dev.iamrat.study.application;

import dev.iamrat.core.study.QuestionDraft;
import dev.iamrat.core.study.StudyAssistant;
import java.util.List;

/** LLM 대신 테스트가 정한 답을 돌려준다. 빈 목록은 LLM 장애와 같다. */
class FakeStudyAssistant implements StudyAssistant {

    List<QuestionDraft> drafts = List.of();
    String lastContent;
    // 풀기·히스토리 경로에 LLM 호출이 섞이지 않았는지 세기 위한 수.
    int calls;

    @Override
    public List<QuestionDraft> draftQuestions(String content, int limit) {
        calls++;
        lastContent = content;
        return drafts;
    }
}
