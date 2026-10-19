package dev.iamrat.study.infrastructure.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HwpxTextTest {

    @TempDir Path dir;

    private long tempFilesBefore;

    @BeforeEach
    void countConversionTempFiles() throws IOException {
        tempFilesBefore = UploadedFileReaderTest.conversionTempFiles();
    }

    @AfterEach
    void leavesNoChildProcessOrTempFile() throws IOException {
        UploadedFileReaderTest.assertNoChildProcessAlive();
        assertThat(UploadedFileReaderTest.conversionTempFiles()).isLessThanOrEqualTo(tempFilesBefore);
    }

    @Test
    @DisplayName("HWPX 본문 글자를 뽑는다")
    void extractsBodyText() throws Exception {
        Path file = Files.write(dir.resolve("note.hwpx"), HwpxFixtures.withText("MVCC 스냅샷은 트랜잭션 시작 시점의 버전 묶음이다."));

        assertThat(HwpxText.read(file).text()).contains("MVCC 스냅샷은 트랜잭션 시작 시점의 버전 묶음이다.");
    }

    @Test
    @DisplayName("문단·줄 바꿈·탭·표 칸과 줄을 나누고, 문장 한가운데 글자 없는 개체가 있어도 문장이 끊기지 않으며, 표와 그림 수를 알린다")
    void keepsLayoutAndSentencesWhole() throws Exception {
        ExtractedText extracted = read(HwpxFixtures.withLayout());

        assertThat(extracted.text()).contains(
            "첫 문단 문장이다.\n앞줄\n뒷줄\t탭뒤\n",
            "격리 수준은 트랜잭션이 서로의 변경을 얼마나 보는지 정한다.",
            "이름\t나이\n홍길동\t20\n표 다음 문단이다.");
        assertThat(extracted.notes()).containsExactly("표 1개는 줄글로 풀렸어요", "그림 1개는 빠졌어요");
    }

    @Test
    @DisplayName("구역 사이도 문단처럼 나눈다")
    void separatesSections() throws Exception {
        assertThat(read(HwpxFixtures.withTwoSections("첫 구역의 마지막 문단이다.", "둘째 구역의 첫 문단이다.")).text())
            .contains("첫 구역의 마지막 문단이다.\n둘째 구역의 첫 문단이다.");
    }

    @Test
    @DisplayName("앞뒤 빈 줄을 뗀다")
    void trimsBlankLinesAtEdges() throws Exception {
        assertThat(read(HwpxFixtures.withParagraphs("", "본문이다.", "")).text()).isEqualTo("본문이다.");
    }

    @Test
    @DisplayName("문자 참조로 들어온 CR은 줄바꿈으로 바꾸고, 줄바꿈·탭 말고 남은 제어 문자는 지운다")
    void leavesNoControlCharactersOtherThanNewlineAndTab() throws Exception {
        assertThat(read(HwpxFixtures.withControlCharacters()).text())
            .contains("가\n나\n다라마")
            .doesNotContainPattern("[\\x00-\\x08\\x0B-\\x1F]");
    }

    @Test
    @DisplayName("HWPX 형식은 zip 서명으로 알아보고, 변환 프로세스로 읽는다")
    void readsHwpxThroughUploadedFileReader() throws Exception {
        byte[] bytes = HwpxFixtures.withText("범위 조건으로 다시 읽으면 팬텀 리드가 생긴다.");

        assertThat(FileFormat.detect("x.bin", bytes)).isEqualTo(FileFormat.HWPX);
        assertThat(new UploadedFileReader().read("x.hwpx", bytes).text()).contains("팬텀 리드가 생긴다.");
    }

    @Test
    @DisplayName("HWPX가 아닌 zip(docx 등, mimetype 없음)은 지원하지 않는 형식으로 거절한다")
    void rejectsZipThatIsNotHwpx() throws Exception {
        byte[] docx = HwpxFixtures.zipWithMimetype("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        byte[] noMimetype = HwpxFixtures.zipWithMimetype(null);

        assertThatThrownBy(() -> new UploadedFileReader().read("report.docx", docx))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
        assertThatThrownBy(() -> new UploadedFileReader().read("archive.zip", noMimetype))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNSUPPORTED_FILE);
    }

    @Test
    @DisplayName("대조: 외부 엔티티를 심은 파일은 JVM 옵션 없이 라이브러리만 쓰면 서버 파일 내용을 글자로 흘린다")
    void leaksServerFileWithoutConversionProcessFlags() throws Exception {
        Path file = Files.write(dir.resolve("leak.hwpx"), HwpxFixtures.withExternalEntity("MARKER"));

        assertThat(HwpxText.read(file).text()).contains("localhost");
    }

    @Test
    @DisplayName("외부 엔티티를 심은 HWPX는 변환 프로세스에서 풀리지 않고 읽을 수 없는 파일로 거절된다")
    void doesNotResolveExternalEntitiesInConversionProcess() throws Exception {
        byte[] bytes = HwpxFixtures.withExternalEntity("MARKER");

        assertThatThrownBy(() -> new UploadedFileReader().read("leak.hwpx", bytes))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }

    private ExtractedText read(byte[] hwpx) throws Exception {
        return HwpxText.read(Files.write(dir.resolve("upload.hwpx"), hwpx));
    }
}
