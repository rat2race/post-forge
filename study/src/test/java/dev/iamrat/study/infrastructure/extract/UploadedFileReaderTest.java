package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UploadedFileReaderTest {

    private static final Duration SETTLE = Duration.ofSeconds(5);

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
        byte[] tooLong = PdfFixtures.pages(new String[301]);

        assertThatThrownBy(() -> reader.read("long.pdf", tooLong))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TOO_MANY_PAGES);
    }

    @Test
    @DisplayName("20MB를 넘는 파일은 변환 전에 거절한다")
    void rejectsLargeFile() {
        assertThatThrownBy(() -> reader.read("big.txt", new byte[20 * 1024 * 1024 + 1]))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.FILE_TOO_LARGE);
    }

    @Test
    @DisplayName("60만 자에 들 수 없는 크기의 텍스트 파일은 글자로 풀기 전에 거절한다")
    void rejectsTextFileTooLongBeforeDecoding() {
        byte[] withBomAtLimit = ("﻿" + "가".repeat(600_000)).getBytes(StandardCharsets.UTF_8);
        byte[] tooLong = "a".repeat(1_800_004).getBytes(StandardCharsets.US_ASCII);

        assertThat(reader.read("limit.txt", withBomAtLimit).text()).hasSize(600_000);
        assertThatThrownBy(() -> reader.read("big.txt", tooLong))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TEXT_TOO_LONG);
    }

    @Test
    @DisplayName("변환 프로세스가 뽑은 글자가 60만 자를 넘으면 글자를 넘기지 않고 거절한다")
    void childRejectsExtractedTextOverLimit() throws Exception {
        assertThat(reader.read("limit.hwpx", HwpxFixtures.withText("가".repeat(600_000))).text()).hasSize(600_000);
        assertThatThrownBy(() -> reader.read("long.hwpx", HwpxFixtures.withText("가".repeat(600_001))))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TEXT_TOO_LONG);
    }

    @Test
    @DisplayName("변환 결과 파일이 8MB를 넘으면 읽지 않고 거절한다")
    void rejectsOversizedChildOutputWithoutReading() throws Exception {
        UploadedFileReader big = new UploadedFileReader(BigOutputMain.class.getName(), Duration.ofSeconds(20), Duration.ofSeconds(1));

        assertThatThrownBy(() -> big.read("big.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.TEXT_TOO_LONG);
    }

    @Test
    @DisplayName("변환 결과 파일이 JSON으로 읽히지 않으면 읽을 수 없는 파일로 알린다")
    void rejectsMalformedChildOutputAsUnreadable() throws Exception {
        UploadedFileReader broken = new UploadedFileReader(BrokenOutputMain.class.getName(), Duration.ofSeconds(20), Duration.ofSeconds(1));

        assertThatThrownBy(() -> broken.read("broken.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }

    @Test
    @DisplayName("시간 안에 끝나지 않는 변환은 프로세스를 끝내고 알린다")
    void killsChildOnTimeout() throws Exception {
        UploadedFileReader slow = new UploadedFileReader(SleepingMain.class.getName(), Duration.ofSeconds(2), Duration.ofSeconds(1));

        assertThatThrownBy(() -> slow.read("slow.pdf", PdfFixtures.pages("x")))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_TIMEOUT);
        assertNoChildProcessAlive();
    }

    @Test
    @DisplayName("변환 프로세스가 메모리 상한을 넘으면 그 프로세스만 끝나고 알리며, 실패 뒤에도 다음 변환을 받는다")
    void reportsChildOutOfMemory() throws Exception {
        UploadedFileReader greedy = new UploadedFileReader(GreedyMain.class.getName(), Duration.ofSeconds(20), Duration.ofSeconds(1));
        byte[] pdf = PdfFixtures.pages("x");

        // 자리를 돌려놓지 않으면 두 번째는 같은 사유가 아니라 바쁘다고 나온다.
        for (int attempt = 0; attempt < 2; attempt++) {
            assertThatThrownBy(() -> greedy.read("bomb.pdf", pdf))
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(StudyErrorCode.CONVERSION_MEMORY_LIMIT);
        }
    }

    @Test
    @DisplayName("인터럽트로 끝나도 변환 프로세스와 임시 파일을 남기지 않는다")
    void cleansUpWhenInterrupted() throws Exception {
        UploadedFileReader slow = new UploadedFileReader(SleepingMain.class.getName(), Duration.ofSeconds(20), Duration.ofSeconds(1));
        byte[] pdf = PdfFixtures.pages("x");
        long tempFilesBefore = conversionTempFiles();
        AtomicReference<Throwable> outcome = new AtomicReference<>();
        Thread converting = new Thread(() -> {
            try {
                slow.read("slow.pdf", pdf);
            } catch (Throwable thrown) {
                outcome.set(thrown);
            }
        }, "interrupted-conversion");

        converting.start();
        await().atMost(SETTLE).until(() -> ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive));
        converting.interrupt();
        converting.join(SETTLE.toMillis());

        assertThat(converting.isAlive()).isFalse();
        assertThat(outcome.get()).isInstanceOf(CustomException.class)
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.CONVERSION_TIMEOUT);
        assertNoChildProcessAlive();
        // 임시 폴더는 다른 프로세스도 쓴다. 이 테스트가 남긴 파일이 없으면 개수가 처음보다 늘지 않는다.
        await().atMost(SETTLE).untilAsserted(() -> assertThat(conversionTempFiles()).isLessThanOrEqualTo(tempFilesBefore));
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

    static void assertNoChildProcessAlive() {
        await().atMost(SETTLE).untilAsserted(() ->
            assertThat(ProcessHandle.current().children().filter(ProcessHandle::isAlive).map(ProcessHandle::pid)).isEmpty());
    }

    static long conversionTempFiles() throws IOException {
        try (Stream<Path> files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            return files.map(file -> file.getFileName().toString())
                .filter(name -> name.startsWith("postforge-upload-") || name.startsWith("postforge-extract-"))
                .count();
        }
    }
}
