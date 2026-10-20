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
        assertThat(QuestionDraftRules.keep(CONTENT,
            new QuestionDraft("REPEATABLE READ는 트랜잭션 시작 시점의 무엇으로 읽나요?", "MVCC 스냅샷", EVIDENCE))).isPresent();
    }

    @Test
    @DisplayName("정답의 공백 차이는 근거와 같은 것으로 본다")
    void answerWhitespaceDifferenceIsAllowed() {
        assertThat(QuestionDraftRules.keep(CONTENT,
            new QuestionDraft("시작 시점의 무엇으로 읽나요?", "MVCC  스냅샷", EVIDENCE))).isPresent();
    }

    @Test
    @DisplayName("근거가 문서에 그대로 없으면 버린다")
    void dropsEvidenceNotInContent() {
        assertThat(QuestionDraftRules.keep(CONTENT,
            new QuestionDraft("무엇으로 읽나요?", "MVCC 스냅샷", "MVCC 스냅샷으로 늘 읽는다고 한다"))).isEmpty();
    }

    @Test
    @DisplayName("정답이 근거 문장 안에 없으면 버린다")
    void dropsAnswerNotInEvidence() {
        assertThat(QuestionDraftRules.keep(CONTENT,
            new QuestionDraft("무엇이 생길 수 있나요?", "팬텀 리드", EVIDENCE))).isEmpty();
    }

    @Test
    @DisplayName("문제 안에 정답이 보이면(공백·대소문자 무시) 근거 문장의 정답 자리를 비운 빈칸 문제로 바꾼다")
    void blanksAnswerInEvidenceWhenQuestionShowsIt() {
        assertThat(QuestionDraftRules.keep(CONTENT,
            new QuestionDraft("mvcc스냅샷은 언제 만들어지나요?", "MVCC 스냅샷", EVIDENCE)))
            .contains(new QuestionDraft("REPEATABLE READ는 트랜잭션 시작 시점의 ____으로 읽는다.", "MVCC 스냅샷", EVIDENCE));
    }

    @Test
    @DisplayName("근거에 정답이 여러 번 나오면 대소문자가 달라도 모두 비운다")
    void blanksEveryOccurrenceIgnoringCase() {
        String evidence = "MVCC는 버전을 여럿 둔다. 그래서 mvcc는 읽기를 막지 않는다.";

        assertThat(QuestionDraftRules.keep(evidence + "\n", new QuestionDraft("MVCC는 무엇을 여럿 두나요?", "MVCC", evidence)))
            .map(QuestionDraft::question)
            .contains("____는 버전을 여럿 둔다. 그래서 ____는 읽기를 막지 않는다.");
    }

    @Test
    @DisplayName("PDF처럼 글자 사이 공백이 어긋난 자리도 같은 정답으로 보고 비운다")
    void blanksAnswerWithDifferentSpacing() {
        String evidence = "격리수준은 트랜잭션끼리 얼마나 떨어져 있는지 정한다. 격리 수준이 높을수록 느리다.";

        assertThat(QuestionDraftRules.keep(evidence + "\n", new QuestionDraft("격리 수준이 높으면 어떻게 되나요?", "격리 수준", evidence)))
            .map(QuestionDraft::question)
            .contains("____은 트랜잭션끼리 얼마나 떨어져 있는지 정한다. ____이 높을수록 느리다.");
    }

    @Test
    @DisplayName("전각으로 적힌 정답도 채점처럼 보통 글자로 보고 비운다")
    void blanksFullWidthAnswer() {
        String evidence = "ＭＶＣＣ는 버전을 여럿 둔다.";

        assertThat(QuestionDraftRules.keep(evidence + "\n", new QuestionDraft("ＭＶＣＣ는 무엇을 여럿 두나요?", "ＭＶＣＣ", evidence)))
            .map(QuestionDraft::question)
            .contains("____는 버전을 여럿 둔다.");
    }

    @Test
    @DisplayName("빈칸 문제도 500자를 넘으면 버린다 — 근거는 1000자까지지만 문제 컬럼은 500자다")
    void dropsClozeOverQuestionLimit() {
        String fits = "MVCC는 " + "가".repeat(493) + ".";
        String over = "MVCC는 " + "가".repeat(494) + ".";

        assertThat(QuestionDraftRules.keep(fits + "\n", new QuestionDraft("MVCC는 무엇인가요?", "MVCC", fits)))
            .map(draft -> draft.question().length())
            .contains(500);
        assertThat(QuestionDraftRules.keep(over + "\n", new QuestionDraft("MVCC는 무엇인가요?", "MVCC", over))).isEmpty();
    }

    @Test
    @DisplayName("빈칸으로 정답을 다 가리지 못하면 버린다")
    void dropsClozeThatStillShowsAnswer() {
        // 채점 정규화(toLowerCase)는 İ를 두 글자(i + 윗점)로 바꾸지만, 정규식의 대소문자 무시는 한 글자씩 비교해 İ를 찾지 못한다.
        String evidence = "İstanbul은 튀르키예에서 가장 큰 도시다.";

        assertThat(QuestionDraftRules.keep(evidence + "\n",
            new QuestionDraft("İstanbul은 어느 나라에 있나요?", "İstanbul", evidence))).isEmpty();
    }

    @Test
    @DisplayName("비었거나 길이 상한을 넘으면 버린다")
    void dropsBlankOrTooLong() {
        assertThat(QuestionDraftRules.keep(CONTENT, new QuestionDraft("무엇으로 읽나요?", " ", EVIDENCE))).isEmpty();
        // NBSP는 String.isBlank가 공백으로 보지 않는다.
        assertThat(QuestionDraftRules.keep(CONTENT, new QuestionDraft("무엇으로 읽나요?", " ", EVIDENCE))).isEmpty();
        assertThat(QuestionDraftRules.keep(CONTENT, new QuestionDraft("무엇으로 읽나요?", null, EVIDENCE))).isEmpty();
        assertThat(QuestionDraftRules.keep(CONTENT, new QuestionDraft(" ", "MVCC 스냅샷", EVIDENCE))).isEmpty();
        assertThat(QuestionDraftRules.keep(CONTENT, new QuestionDraft("가".repeat(501), "MVCC 스냅샷", EVIDENCE))).isEmpty();
    }

    @Test
    @DisplayName("정답은 근거 안에 그대로 있어도 100자를 넘으면 버린다")
    void dropsAnswerOverLimitEvenWhenInEvidence() {
        String evidence = "이 문장의 정답 용어는 " + "x".repeat(101) + "이다.";
        String content = evidence + "\n";

        assertThat(QuestionDraftRules.keep(content,
            new QuestionDraft("정답 용어는 무엇인가요?", "x".repeat(100), evidence))).isPresent();
        assertThat(QuestionDraftRules.keep(content,
            new QuestionDraft("정답 용어는 무엇인가요?", "x".repeat(101), evidence))).isEmpty();
    }

    @Test
    @DisplayName("근거는 문서에 그대로 있어도 1000자를 넘으면 버린다")
    void dropsEvidenceOverLimitEvenWhenInContent() {
        String head = "MVCC 스냅샷으로 읽는다. ";
        String evidence = head + "가".repeat(1000 - head.length());
        String content = evidence + "가\n";

        assertThat(QuestionDraftRules.keep(content, new QuestionDraft("무엇으로 읽나요?", "MVCC 스냅샷", evidence))).isPresent();
        assertThat(QuestionDraftRules.keep(content, new QuestionDraft("무엇으로 읽나요?", "MVCC 스냅샷", evidence + "가"))).isEmpty();
    }
}
