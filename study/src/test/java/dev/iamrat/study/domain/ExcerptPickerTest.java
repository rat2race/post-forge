package dev.iamrat.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExcerptPickerTest {

    @Test
    @DisplayName("4000자 이하 자료는 그대로 보낸다")
    void shortContentIsSentAsIs() {
        String content = "가".repeat(4_000);

        assertThat(ExcerptPicker.pick(content)).isSameAs(content);
    }

    @Test
    @DisplayName("긴 자료는 4000자 안으로 앞·가운데·끝을 고르게 떼고, 뗀 조각은 원문 그대로다")
    void longContentIsSampledEvenlyAndVerbatim() {
        StringBuilder content = new StringBuilder();
        for (int part = 0; part < 8; part++) {
            for (int line = 0; line < 50; line++) {
                content.append("구간").append(part).append(" 문장 ").append(line).append("은 이렇게 끝난다.\n");
            }
        }

        String picked = ExcerptPicker.pick(content.toString());

        assertThat(picked).hasSizeLessThanOrEqualTo(ExcerptPicker.LIMIT);
        for (int part = 0; part < 8; part++) {
            assertThat(picked).contains("구간" + part + " ");
        }
        for (String excerpt : picked.split(ExcerptPicker.SEPARATOR)) {
            assertThat(content.toString()).contains(excerpt);
        }
    }

    @Test
    @DisplayName("구간은 가까운 다음 줄 처음에서 시작하고, 줄바꿈이 멀면 그 자리에서 시작한다")
    void startsAtNearbyLineStart() {
        assertThat(ExcerptPicker.startOfLine("abc", 0, 3)).isZero();
        assertThat(ExcerptPicker.startOfLine("ab\ncd", 1, 10)).isEqualTo(3);
        assertThat(ExcerptPicker.startOfLine("abcdefgh\nz", 1, 3)).isEqualTo(1);
    }

    @Test
    @DisplayName("구간은 뒤쪽 절반 안의 문장 끝에서 끝나고, 없으면 그 자리에서 자르되 이모지를 반으로 가르지 않는다")
    void endsAtSentenceInBackHalf() {
        assertThat(ExcerptPicker.endOfSentence("aaaaaa.bbbbbb", 0, 10)).isEqualTo(7);
        assertThat(ExcerptPicker.endOfSentence("aaaa.bbbbbbbb", 0, 10)).isEqualTo(10);
        assertThat(ExcerptPicker.endOfSentence("abc", 0, 3)).isEqualTo(3);
        assertThat(ExcerptPicker.endOfSentence("aaaaaaaa😀bb", 0, 9)).isEqualTo(8);
    }
}
