package dev.iamrat.study.domain;

import dev.iamrat.core.study.QuestionDraft;

/**
 * LLM 초안을 문제로 남길지 정한다. 네 조건을 모두 만족해야 남긴다.
 * 길이 상한은 study_questions 컬럼 길이와 같다.
 */
public final class QuestionDraftRules {

    private static final int QUESTION_MAX = 500;
    private static final int ANSWER_MAX = 100;
    private static final int EVIDENCE_MAX = 1000;

    private QuestionDraftRules() {
    }

    public static boolean isUsable(String content, QuestionDraft draft) {
        String question = draft.question();
        String answer = draft.answer();
        String evidence = draft.evidence();
        if (question == null || question.isBlank() || question.length() > QUESTION_MAX) {
            return false;
        }
        if (evidence == null || evidence.length() > EVIDENCE_MAX || !EvidenceVerifier.isQuoted(content, evidence)) {
            return false;
        }
        if (answer == null || answer.isBlank() || answer.length() > ANSWER_MAX
            || !EvidenceVerifier.normalize(evidence).contains(EvidenceVerifier.normalize(answer))) {
            return false;
        }
        // 문제에 정답이 들어 있으면 읽기만 해도 맞힌다. 채점과 같은 정규화로 본다.
        return !AnswerMatcher.normalize(question).contains(AnswerMatcher.normalize(answer));
    }
}
