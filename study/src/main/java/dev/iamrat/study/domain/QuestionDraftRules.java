package dev.iamrat.study.domain;

import dev.iamrat.core.study.QuestionDraft;
import java.text.Normalizer;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * LLM 초안을 문제로 남길지 정한다. 네 조건을 모두 만족해야 남긴다.
 * 문제에 정답이 보이는 초안은 버리지 않고 근거 문장의 정답 자리를 비운 빈칸 문제로 바꾼다.
 * 길이 상한은 study_questions 컬럼 길이와 같다.
 */
public final class QuestionDraftRules {

    private static final int QUESTION_MAX = 500;
    private static final int ANSWER_MAX = 100;
    private static final int EVIDENCE_MAX = 1000;
    private static final String BLANK = "____";

    private QuestionDraftRules() {
    }

    /** 남길 초안을 돌려준다. 문제를 빈칸 문제로 바꿨으면 바꾼 초안을, 버릴 초안이면 빈 값을 돌려준다. */
    public static Optional<QuestionDraft> keep(String content, QuestionDraft draft) {
        String question = draft.question();
        String answer = draft.answer();
        String evidence = draft.evidence();
        if (question == null || question.isBlank()) {
            return Optional.empty();
        }
        if (evidence == null || evidence.length() > EVIDENCE_MAX || !EvidenceVerifier.isQuoted(content, evidence)) {
            return Optional.empty();
        }
        // 정답이 비었는지도 채점처럼 정규화해서 본다. NBSP처럼 isBlank가 놓치는 공백만 있으면 빈 정답이다.
        if (AnswerMatcher.normalize(answer).isEmpty() || answer.length() > ANSWER_MAX
            || !EvidenceVerifier.normalize(evidence).contains(EvidenceVerifier.normalize(answer))) {
            return Optional.empty();
        }
        // 문제에 정답이 보이면 읽기만 해도 맞힌다. 근거 문장으로 빈칸 문제를 만들고, 그 문제도 아래 검사를 똑같이 받는다.
        if (showsAnswer(question, answer)) {
            question = blank(evidence, answer);
        }
        if (question.length() > QUESTION_MAX || showsAnswer(question, answer)) {
            return Optional.empty();
        }
        return Optional.of(new QuestionDraft(question, answer, evidence));
    }

    // 채점과 같은 정규화로 본다.
    private static boolean showsAnswer(String question, String answer) {
        return AnswerMatcher.normalize(question).contains(AnswerMatcher.normalize(answer));
    }

    // 채점처럼 NFKC로 맞추고 공백·대소문자 차이를 무시해 정답을 찾고, 근거 문장에서 나오는 자리마다 빈칸으로 바꾼다.
    private static String blank(String evidence, String answer) {
        String spaced = AnswerMatcher.normalize(answer).codePoints()
            .mapToObj(c -> Pattern.quote(Character.toString(c)))
            .collect(Collectors.joining("[\\s\\p{Z}]*"));
        return Pattern.compile(spaced, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
            .matcher(Normalizer.normalize(evidence, Normalizer.Form.NFKC))
            .replaceAll(BLANK);
    }
}
