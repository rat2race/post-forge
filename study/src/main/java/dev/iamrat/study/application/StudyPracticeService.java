package dev.iamrat.study.application;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.domain.StudyQuestion;
import dev.iamrat.study.domain.StudyQuestionRepository;
import dev.iamrat.study.support.error.StudyErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 문제 풀기. 채점은 정답 용어와 비교만 하고, 이 서비스는 StudyAssistant를 갖지 않아 LLM을 부를 수 없다. */
@Service
@RequiredArgsConstructor
public class StudyPracticeService {

    public record AnswerResult(boolean correct, String answer, String evidence, int wrongCount) {
    }

    private final StudyQuestionRepository questionRepository;

    @Transactional
    public AnswerResult answer(Long ownerAccountId, Long questionId, String input) {
        StudyQuestion question = questionRepository.findByIdAndOwnerAccountId(questionId, ownerAccountId)
            .orElseThrow(() -> new CustomException(StudyErrorCode.QUESTION_NOT_FOUND));
        boolean correct = question.submit(input);
        return new AnswerResult(correct, question.getAnswer(), question.getEvidence(), question.getWrongCount());
    }
}
