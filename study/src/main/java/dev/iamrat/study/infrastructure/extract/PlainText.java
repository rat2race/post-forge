package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** TXT·MD는 라이브러리 없이 이 JVM에서 읽는다. UTF-8로 읽고, 깨지면 한국어 윈도우 기본값(MS949)으로 다시 읽는다. */
final class PlainText {

    private static final String KOREAN_WINDOWS = "MS949";

    private PlainText() {
    }

    static ExtractedText read(byte[] bytes) {
        for (byte b : bytes) {
            if (b == 0) {
                throw new CustomException(StudyErrorCode.UNSUPPORTED_FILE);
            }
        }
        String text = decode(bytes, StandardCharsets.UTF_8);
        if (text == null && Charset.isSupported(KOREAN_WINDOWS)) {
            text = decode(bytes, Charset.forName(KOREAN_WINDOWS));
        }
        if (text == null) {
            throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
        }
        return new ExtractedText(text.startsWith("\uFEFF") ? text.substring(1) : text, List.of());
    }

    private static String decode(byte[] bytes, Charset charset) {
        try {
            return charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }
}
