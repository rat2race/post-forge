package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlainTextTest {

    @Test
    @DisplayName("UTF-8로 읽고 BOM은 뗀다")
    void readsUtf8WithoutBom() {
        byte[] bytes = "\uFEFF격리 수준".getBytes(StandardCharsets.UTF_8);

        assertThat(PlainText.read(bytes).text()).isEqualTo("격리 수준");
    }

    @Test
    @DisplayName("UTF-8로 깨지면 한국어 윈도우 기본값(MS949)으로 다시 읽는다")
    void fallsBackToMs949() {
        byte[] bytes = "격리 수준".getBytes(Charset.forName("MS949"));

        assertThat(PlainText.read(bytes).text()).isEqualTo("격리 수준");
    }

    @Test
    @DisplayName("NUL 바이트가 있으면 텍스트 파일이 아니다")
    void rejectsBinary() {
        assertThatThrownBy(() -> PlainText.read(new byte[] {'a', 0, 'b'}))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
    }
}
