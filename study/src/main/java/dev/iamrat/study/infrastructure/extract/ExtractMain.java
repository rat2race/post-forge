package dev.iamrat.study.infrastructure.extract;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.domain.StudySource;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/**
 * 변환 프로세스의 진입점. UploadedFileReader가 별도 JVM으로 띄운다.
 * 라이브러리가 큰 압축을 풀다 메모리를 넘기거나 끝나지 않아도 피해가 이 프로세스에서 끝난다.
 * 인자는 형식, 입력 파일, 결과 파일이다. 결과는 JSON({"text","notes"} 또는 {"error","detail"})으로 쓴다.
 * 표준 출력은 쓰지 않는다. 라이브러리 로그가 섞이기 때문이다.
 */
public final class ExtractMain {

    private static final ObjectMapper JSON = new ObjectMapper();

    private ExtractMain() {
    }

    public static void main(String[] args) throws IOException {
        FileFormat format = FileFormat.valueOf(args[0]);
        Path input = Path.of(args[1]);
        Path output = Path.of(args[2]);
        Map<String, Object> result;
        try {
            ExtractedText extracted = read(format, input);
            // 넘기면 앱 JVM이 상한을 보기도 전에 그 글자를 모두 메모리에 올린다. 상한은 여기서 본다.
            if (extracted.text().length() > StudySource.MAX_CONTENT_LENGTH) {
                throw new CustomException(StudyErrorCode.TEXT_TOO_LONG);
            }
            result = Map.of("text", extracted.text(), "notes", extracted.notes());
        } catch (CustomException rejected) {
            result = Map.of("error", rejected.getErrorCode().name(), "detail", "rejected");
        } catch (Exception unreadable) {
            result = Map.of("error", "UNREADABLE_FILE", "detail", unreadable.getClass().getName());
        }
        JSON.writeValue(output.toFile(), result);
    }

    private static ExtractedText read(FileFormat format, Path input) throws Exception {
        return switch (format) {
            case PDF -> PdfText.read(input);
            case HWP -> HwpText.read(input);
            case HWPX -> HwpxText.read(input);
            case TEXT -> throw new IllegalArgumentException("텍스트는 변환 프로세스 밖에서 읽는다");
        };
    }
}
