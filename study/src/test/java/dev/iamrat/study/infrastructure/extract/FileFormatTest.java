package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FileFormatTest {

    @Test
    @DisplayName("PDF는 이름이 아니라 앞 바이트로 알아본다")
    void detectsPdfByMagicBytes() throws Exception {
        assertThat(FileFormat.detect("lecture.bin", PdfFixtures.pages("hello"))).isEqualTo(FileFormat.PDF);
    }

    @Test
    @DisplayName("HWP는 OLE2 서명으로 알아본다")
    void detectsHwpByOle2Signature() throws Exception {
        assertThat(FileFormat.detect("lecture.dat", HwpFixtures.withText("본문"))).isEqualTo(FileFormat.HWP);
    }

    @Test
    @DisplayName("HWPX는 zip 서명으로 알아본다")
    void detectsHwpxByZipSignature() throws Exception {
        assertThat(FileFormat.detect("lecture.dat", HwpxFixtures.withText("본문"))).isEqualTo(FileFormat.HWPX);
    }

    @Test
    @DisplayName("TXT·MD는 확장자로 고른다")
    void detectsTextByExtension() {
        byte[] text = "내용".getBytes(StandardCharsets.UTF_8);
        assertThat(FileFormat.detect("note.txt", text)).isEqualTo(FileFormat.TEXT);
        assertThat(FileFormat.detect("NOTE.MD", text)).isEqualTo(FileFormat.TEXT);
    }

    @Test
    @DisplayName("이름이 .pdf여도 내용이 PDF가 아니면, 그리고 모르는 형식이면 거절한다")
    void rejectsMismatchOrUnknown() {
        byte[] text = "내용".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> FileFormat.detect("fake.pdf", text))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
        assertThatThrownBy(() -> FileFormat.detect("slides.pptx", text))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
    }
}
