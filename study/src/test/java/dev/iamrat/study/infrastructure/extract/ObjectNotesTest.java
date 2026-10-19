package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ObjectNotesTest {

    @Test
    @DisplayName("표와 그림 수를 놓친 것으로 알리고, 0이면 말하지 않는다")
    void describesTablesAndPictures() {
        assertThat(ObjectNotes.of(2, 5)).containsExactly("표 2개는 줄글로 풀렸어요", "그림 5개는 빠졌어요");
        assertThat(ObjectNotes.of(0, 0)).isEmpty();
    }
}
