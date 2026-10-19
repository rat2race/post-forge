package dev.iamrat.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.core.study.QuestionDraft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class QuestionDraftRulesTest {

    private static final String CONTENT = """
        READ COMMITTED는 커밋된 데이터만 읽는다.
        REPEATABLE READ는 트랜잭션 시작 시점의 MVCC 스냅샷으로 읽는다.
        """;
    private static final String EVIDENCE = "REPEATABLE READ는 트랜잭션 시작 시점의 MVCC 스냅샷으로 읽는다.";

    @Test
    @DisplayName("근거가 문서에, 정답이 근거에 그대로 있고 문제에 정답이 없으면 남긴다")
    void keepsGroundedDraft() {
        assertThat(QuestionDraftRules.isUsable(CONTENT,
            new QuestionDraft("REPEATABLE READ는 트랜잭션 시작 시점의 무엇으로 읽나요?", "MVCC 스냅샷", EVIDENCE))).isTrue();
    }

    @Test
    @DisplayName("정답의 공백 차이는 근거와 같은 것으로 본다")
    void answerWhitespaceDifferenceIsAllowed() {
        assertThat(QuestionDraftRules.isUsable(CONTENT,
            new QuestionDraft("시작 시점의 무엇으로 읽나요?", "MVCC  스냅샷", EVIDENCE))).isTrue();
    }

    @Test
    @DisplayName("근거가 문서에 그대로 없으면 버린다")
    void dropsEvidenceNotInContent() {
        assertThat(QuestionDraftRules.isUsable(CONTENT,
            new QuestionDraft("무엇으로 읽나요?", "MVCC 스냅샷", "MVCC 스냅샷으로 늘 읽는다고 한다"))).isFalse();
    }

    @Test
    @DisplayName("정답이 근거 문장 안에 없으면 버린다")
    void dropsAnswerNotInEvidence() {
        assertThat(QuestionDraftRules.isUsable(CONTENT,
            new QuestionDraft("무엇이 생길 수 있나요?", "팬텀 리드", EVIDENCE))).isFalse();
    }

    @Test
    @DisplayName("문제 안에 정답이 들어 있으면(공백·대소문자 무시) 버린다")
    void dropsQuestionThatContainsAnswer() {
        assertThat(QuestionDraftRules.isUsable(CONTENT,
            new QuestionDraft("mvcc스냅샷은 언제 만들어지나요?", "MVCC 스냅샷", EVIDENCE))).isFalse();
    }

    @Test
    @DisplayName("비었거나 길이 상한을 넘으면 버린다")
    void dropsBlankOrTooLong() {
        assertThat(QuestionDraftRules.isUsable(CONTENT, new QuestionDraft("무엇으로 읽나요?", " ", EVIDENCE))).isFalse();
        // NBSP는 String.isBlank가 공백으로 보지 않는다.
        assertThat(QuestionDraftRules.isUsable(CONTENT, new QuestionDraft("무엇으로 읽나요?", " ", EVIDENCE))).isFalse();
        assertThat(QuestionDraftRules.isUsable(CONTENT, new QuestionDraft("무엇으로 읽나요?", null, EVIDENCE))).isFalse();
        assertThat(QuestionDraftRules.isUsable(CONTENT, new QuestionDraft(" ", "MVCC 스냅샷", EVIDENCE))).isFalse();
        assertThat(QuestionDraftRules.isUsable(CONTENT, new QuestionDraft("가".repeat(501), "MVCC 스냅샷", EVIDENCE))).isFalse();
    }

    @Test
    @DisplayName("정답은 근거 안에 그대로 있어도 100자를 넘으면 버린다")
    void dropsAnswerOverLimitEvenWhenInEvidence() {
        String evidence = "이 문장의 정답 용어는 " + "x".repeat(101) + "이다.";
        String content = evidence + "\n";

        assertThat(QuestionDraftRules.isUsable(content,
            new QuestionDraft("정답 용어는 무엇인가요?", "x".repeat(100), evidence))).isTrue();
        assertThat(QuestionDraftRules.isUsable(content,
            new QuestionDraft("정답 용어는 무엇인가요?", "x".repeat(101), evidence))).isFalse();
    }

    @Test
    @DisplayName("근거는 문서에 그대로 있어도 1000자를 넘으면 버린다")
    void dropsEvidenceOverLimitEvenWhenInContent() {
        String head = "MVCC 스냅샷으로 읽는다. ";
        String evidence = head + "가".repeat(1000 - head.length());
        String content = evidence + "가\n";

        assertThat(QuestionDraftRules.isUsable(content, new QuestionDraft("무엇으로 읽나요?", "MVCC 스냅샷", evidence))).isTrue();
        assertThat(QuestionDraftRules.isUsable(content, new QuestionDraft("무엇으로 읽나요?", "MVCC 스냅샷", evidence + "가"))).isFalse();
    }
}
