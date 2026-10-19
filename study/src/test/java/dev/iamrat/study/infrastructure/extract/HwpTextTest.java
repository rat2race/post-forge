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

class HwpTextTest {

    @TempDir Path dir;

    @Test
    @DisplayName("HWP 본문 글자를 뽑는다")
    void extractsBodyText() throws Exception {
        Path file = Files.write(dir.resolve("note.hwp"), HwpFixtures.withText("트랜잭션 격리 수준은 동시에 실행되는 트랜잭션이 서로의 변경을 얼마나 보는지 정한다."));

        assertThat(HwpText.read(file).text()).contains("트랜잭션 격리 수준은 동시에 실행되는 트랜잭션이");
    }

    @Test
    @DisplayName("탭과 줄 바꿈을 살린다")
    void keepsTabsAndLineBreaks() throws Exception {
        assertThat(textOf(HwpFixtures.withLayout())).contains("앞줄\n뒷줄\t탭뒤");
    }

    @Test
    @DisplayName("문장 한가운데 글자 없는 개체가 있어도 문장이 끊기지 않는다")
    void keepsSentenceWholeAroundObjectWithoutText() throws Exception {
        assertThat(textOf(HwpFixtures.withLayout())).contains("격리 수준은 트랜잭션이 서로의 변경을 얼마나 보는지 정한다.");
    }

    @Test
    @DisplayName("표는 칸을 탭으로, 줄을 줄바꿈으로 나누고 다음 문단과 붙지 않는다")
    void separatesTableCellsAndRows() throws Exception {
        assertThat(textOf(HwpFixtures.withLayout())).contains("이름\t나이\n홍길동\t20\n표 다음 문단이다.");
    }

    @Test
    @DisplayName("글자 없는 표 칸도 칸 구분이 남는다")
    void keepsColumnOfBlankTableCell() throws Exception {
        assertThat(textOf(HwpFixtures.withBlankTableCell())).contains("가\t\t라");
    }

    @Test
    @DisplayName("표가 있으면 줄글로 풀렸다고 알린다")
    void reportsTables() throws Exception {
        assertThat(read(HwpFixtures.withLayout()).notes()).containsExactly("표 1개는 줄글로 풀렸어요");
    }

    @Test
    @DisplayName("머리말 글이 다음 문단과 붙지 않는다")
    void doesNotFuseHeaderWithNextParagraph() throws Exception {
        assertThat(textOf(HwpFixtures.withLayout())).contains("머리말 텍스트\n첫 문단 문장이다.");
    }

    @Test
    @DisplayName("앞뒤 빈 줄이 없고, 줄바꿈·탭 말고는 제어 문자가 없다")
    void trimsEdgesAndLeavesNoOtherControlCharacters() throws Exception {
        String text = textOf(HwpFixtures.withLayout());

        assertThat(text).isEqualTo(text.strip());
        assertThat(text).doesNotContainPattern("[\\x00-\\x08\\x0B-\\x1F]");
    }

    @Test
    @DisplayName("HWP 형식은 앞 바이트(OLE2)로 알아보고, 변환 프로세스로 읽는다")
    void readsHwpThroughUploadedFileReader() throws Exception {
        byte[] bytes = HwpFixtures.withText("팬텀 리드는 범위 조건으로 다시 읽을 때 생긴다.");

        assertThat(FileFormat.detect("x.bin", bytes)).isEqualTo(FileFormat.HWP);
        assertThat(new UploadedFileReader().read("x.hwp", bytes).text()).contains("팬텀 리드는");
    }

    @Test
    @DisplayName("OLE2지만 HWP가 아니거나 깨진 파일은 읽을 수 없다고 알린다")
    void rejectsBrokenHwp() {
        byte[] broken = new byte[4096];
        System.arraycopy(new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1}, 0, broken, 0, 8);

        assertThatThrownBy(() -> new UploadedFileReader().read("broken.hwp", broken))
            .extracting(e -> ((CustomException) e).getErrorCode())
            .isEqualTo(StudyErrorCode.UNREADABLE_FILE);
    }

    private String textOf(byte[] hwp) throws Exception {
        return read(hwp).text();
    }

    private ExtractedText read(byte[] hwp) throws Exception {
        return HwpText.read(Files.write(dir.resolve("upload.hwp"), hwp));
    }
}
