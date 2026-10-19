package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UploadedFileReaderTest {

    private final UploadedFileReader reader = new UploadedFileReader();

    @Test
    @DisplayName("텍스트 파일은 변환 프로세스 없이 바로 읽는다")
    void readsTextInProcess() {
        assertThat(reader.read("note.md", "# 격리 수준".getBytes(StandardCharsets.UTF_8)).text()).isEqualTo("# 격리 수준");
    }

    @Test
    @DisplayName("PDF는 변환 프로세스에서 읽어 글자와 놓친 것을 돌려받는다")
    void readsPdfThroughChildProcess() throws Exception {
        ExtractedText extracted = reader.read("lecture.pdf", PdfFixtures.withImage("Snapshot isolation."));

        assertThat(extracted.text()).contains("Snapshot isolation.");
        assertThat(extracted.notes()).containsExactly("그림 1개는 빠졌어요");
    }

    @Test
    @DisplayName("변환 프로세스가 고른 거절 사유를 그대로 전한다")
    void relaysChildRejection() throws Exception {
        assertThatThrownBy(() -> reader.read("secret.pdf", PdfFixtures.encrypted("Secret.")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }

    @Test
    @DisplayName("20MB를 넘는 파일은 변환 전에 거절한다")
    void rejectsLargeFile() {
        assertThatThrownBy(() -> reader.read("big.txt", new byte[20 * 1024 * 1024 + 1]))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.FILE_TOO_LARGE);
    }

    @Test
    @DisplayName("시간 안에 끝나지 않는 변환은 프로세스를 끝내고 알린다")
    void killsChildOnTimeout() throws Exception {
        UploadedFileReader slow = new UploadedFileReader(SleepingMain.class.getName(), Duration.ofSeconds(2), Duration.ofSeconds(1));

        assertThatThrownBy(() -> slow.read("slow.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_TIMEOUT);
    }

    @Test
    @DisplayName("변환 프로세스가 메모리 상한을 넘으면 그 프로세스만 끝나고 알린다")
    void reportsChildOutOfMemory() throws Exception {
        UploadedFileReader greedy = new UploadedFileReader(GreedyMain.class.getName(), Duration.ofSeconds(20), Duration.ofSeconds(1));

        assertThatThrownBy(() -> greedy.read("bomb.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_MEMORY_LIMIT);
    }

    @Test
    @DisplayName("다른 변환이 도는 동안 기다려도 자리가 나지 않으면 바쁘다고 알린다")
    void busyWhileAnotherConversionRuns() throws Exception {
        UploadedFileReader single = new UploadedFileReader(SleepingMain.class.getName(), Duration.ofSeconds(3), Duration.ofMillis(200));
        byte[] pdf = PdfFixtures.pages("x");
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> {
            try {
                single.read("first.pdf", pdf);
            } catch (CustomException expectedTimeout) {
                // 첫 변환은 3초 뒤 시간 초과로 끝난다.
            }
        });
        Thread.sleep(500);

        assertThatThrownBy(() -> single.read("second.pdf", pdf))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_BUSY);
        first.join();
    }
}
