package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.util.Locale;

/** 올린 파일의 형식. 확장자가 아니라 파일 앞 바이트로 판별하고, 텍스트만 확장자로 고른다. */
enum FileFormat {
    PDF, HWP, HWPX, TEXT;

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    // OLE2 복합 문서. HWP 5.x가 이 틀을 쓴다. 다른 OLE2(옛 .doc 등)는 변환 프로세스가 못 읽는다고 알린다.
    private static final byte[] OLE2_MAGIC = {
        (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
    // zip. HWPX 후보로 본다. 변환 프로세스가 mimetype을 확인해 HWPX가 아닌 zip(docx 등)은 지원하지 않는 형식으로 거절한다.
    private static final byte[] ZIP_MAGIC = {'P', 'K', 3, 4};

    static FileFormat detect(String filename, byte[] bytes) {
        if (startsWith(bytes, PDF_MAGIC)) {
            return PDF;
        }
        if (startsWith(bytes, OLE2_MAGIC)) {
            return HWP;
        }
        if (startsWith(bytes, ZIP_MAGIC)) {
            return HWPX;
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
