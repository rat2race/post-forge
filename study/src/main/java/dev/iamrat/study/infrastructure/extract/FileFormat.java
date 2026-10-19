package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.util.Locale;

/** 올린 파일의 형식. 확장자가 아니라 파일 앞 바이트로 판별하고, 텍스트만 확장자로 고른다. */
enum FileFormat {
    PDF, TEXT;

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};

    static FileFormat detect(String filename, byte[] bytes) {
        if (startsWith(bytes, PDF_MAGIC)) {
            return PDF;
        }
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".txt") || name.endsWith(".md")) {
            return TEXT;
        }
        throw new CustomException(StudyErrorCode.UNSUPPORTED_FILE);
    }

    static boolean startsWith(byte[] bytes, byte[] magic) {
        if (bytes.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (bytes[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }
}
