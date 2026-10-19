package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfTextTest {

    @TempDir Path dir;

    private Path write(byte[] bytes) throws Exception {
        return Files.write(dir.resolve("upload.pdf"), bytes);
    }

    @Test
    @DisplayName("쪽마다 글자를 뽑고, 글자 없는 쪽은 스캔일 수 있다고 알린다")
    void extractsTextAndReportsBlankPages() throws Exception {
        ExtractedText extracted = PdfText.read(write(PdfFixtures.pages("Read committed reads committed data.", null, "Phantom reads can happen.")));

        assertThat(extracted.text()).contains("Read committed reads committed data.", "Phantom reads can happen.");
        assertThat(extracted.notes()).containsExactly("2쪽은 글자를 읽지 못했어요. 스캔한 이미지일 수 있어요");
    }

    @Test
    @DisplayName("쪽에 붙은 그림 수를 알린다")
    void reportsImages() throws Exception {
        ExtractedText extracted = PdfText.read(write(PdfFixtures.withImage("Snapshot isolation.")));

        assertThat(extracted.notes()).containsExactly("그림 1개는 빠졌어요");
    }

    @Test
    @DisplayName("300쪽을 넘으면 거절한다")
    void rejectsTooManyPages() throws Exception {
        Path file = write(PdfFixtures.pages(new String[301]));

        assertThatThrownBy(() -> PdfText.read(file))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TOO_MANY_PAGES);
    }

    @Test
    @DisplayName("열람 암호가 걸린 PDF는 읽을 수 없다고 알린다")
    void rejectsPasswordProtected() throws Exception {
        Path file = write(PdfFixtures.encrypted("Secret."));

        assertThatThrownBy(() -> PdfText.read(file))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }
}
