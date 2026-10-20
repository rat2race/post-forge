package dev.iamrat.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AnswerMatcherTest {

    @Test
    @DisplayName("공백을 모두 지우고 소문자로 맞춘다 — 한글 PDF에서 글자 사이 공백이 어긋나도 같은 용어다")
    void normalizeRemovesAllWhitespaceAndLowercases() {
        assertThat(AnswerMatcher.normalize("  MVCC  스냅 샷 ")).isEqualTo("mvcc스냅샷");
    }

    @Test
    @DisplayName("자모가 분해된 한글(NFD)도 같은 글자로 본다")
    void normalizeComposesHangul() {
        String decomposed = Normalizer.normalize("스냅샷", Normalizer.Form.NFD);
        assertThat(AnswerMatcher.normalize(decomposed)).isEqualTo("스냅샷");
    }

    @Test
    @DisplayName("정규화한 답과 정답이 같으면 맞다")
    void matchesSameTermIgnoringCaseAndSpaces() {
        assertThat(AnswerMatcher.matches("mvcc 스냅샷", "MVCC 스냅샷")).isTrue();
    }

    @Test
    @DisplayName("문서에 나온 용어가 아니면(일부·동의어) 틀리다")
    void rejectsPartialOrSynonym() {
        assertThat(AnswerMatcher.matches("MVCC", "MVCC 스냅샷")).isFalse();
        assertThat(AnswerMatcher.matches("다중 버전 동시성 제어", "MVCC")).isFalse();
    }

    @Test
    @DisplayName("전각 영문은 보통 글자와 같은 용어다 — 문서에 ＭＶＣＣ로 적혀도 MVCC로 맞힌다")
    void matchesFullWidthTerm() {
        assertThat(AnswerMatcher.matches("MVCC", "ＭＶＣＣ")).isTrue();
    }

    @Test
    @DisplayName("조사가 붙은 답은 문서의 용어가 아니므로 틀리다")
    void rejectsTrailingParticle() {
        assertThat(AnswerMatcher.matches("격리 수준이", "격리 수준")).isFalse();
    }

    @Test
    @DisplayName("빈 답이나 빈 정답은 맞지 않는다")
    void blankNeverMatches() {
        assertThat(AnswerMatcher.matches(null, "MVCC")).isFalse();
        assertThat(AnswerMatcher.matches("", "")).isFalse();
    }
}
