package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import kr.dogfoot.hwpxlib.commonstrings.MineTypes;
import kr.dogfoot.hwpxlib.commonstrings.ZipEntryName;
import kr.dogfoot.hwpxlib.object.HWPXFile;
import kr.dogfoot.hwpxlib.object.common.ObjectType;
import kr.dogfoot.hwpxlib.object.content.section_xml.SectionXMLFile;
import kr.dogfoot.hwpxlib.reader.HWPXReader;
import kr.dogfoot.hwpxlib.tool.finder.ObjectFinder;
import kr.dogfoot.hwpxlib.tool.textextractor.TextExtractMethod;
import kr.dogfoot.hwpxlib.tool.textextractor.TextExtractor;
import kr.dogfoot.hwpxlib.tool.textextractor.TextMarks;

/**
 * HWPX의 글자를 뽑는다. 표 안 글자는 문단 사이에 줄글로 넣는다. 변환 프로세스(ExtractMain) 안에서만 부른다.
 * hwpxlib은 SAX 파서의 외부 엔티티를 끄지 않는다. 막는 일은 변환 프로세스의 JVM 옵션이 맡는다(UploadedFileReader).
 * ponytail: 각주·미주·머리말·꼬리말 글은 hwpxlib 추출기가 내지 않아 빠지고, 문단 번호·글머리표는 넣지 않으며, 하이픈은 '_'로 나온다.
 * 문장 가운데 끼운 표·글상자는 그 자리에서 문장을 가른다. 문단 글 뒤로 보내려면 Append 방식에 개체 앞뒤 줄바꿈 표시를 더하되, 표만 든 문단 앞뒤에 빈 줄이 생긴다.
 */
final class HwpxText {

    private static final int MIMETYPE_LIMIT = 64;

    private HwpxText() {
    }

    static ExtractedText read(Path file) throws Exception {
        requireHwpxMimetype(file);
        HWPXFile hwpx = HWPXReader.fromFile(file.toFile());
        // 표시를 비워 두면 문단과 칸이 붙어 버린다. 근거 문장이 이어 붙지 않게 줄바꿈과 탭을 넣는다.
        TextMarks marks = new TextMarks()
            .paraSeparatorAnd("\n").lineBreakAnd("\n").tabAnd("\t")
            .tableRowSeparatorAnd("\n").tableCellSeparatorAnd("\t");
        StringBuilder text = new StringBuilder();
        int tables = 0;
        int pictures = 0;
        for (SectionXMLFile section : hwpx.sectionXMLFileList().items()) {
            // hwpxlib은 구역 사이에 구분 기호를 넣지 않아서 구역마다 따로 뽑아 줄바꿈으로 잇는다.
            text.append(TextExtractor.extractFrom(section, TextExtractMethod.InsertControlTextBetweenParagraphText, marks)).append('\n');
            tables += ObjectFinder.find(section, (object, path) -> object._objectType() == ObjectType.hp_tbl, false).length;
            pictures += ObjectFinder.find(section, (object, path) -> object._objectType() == ObjectType.hp_pic, false).length;
        }
        return new ExtractedText(clean(text.toString()), ObjectNotes.of(tables, pictures));
    }

    /**
     * 문자 참조(&amp;#13;)로 들어온 CR은 파서가 줄 끝을 맞추듯 줄바꿈으로 바꾸고, 줄바꿈·탭 말고 남은 제어 문자(XML 1.1 문서에서 올 수 있다)는 지운다.
     * 첫·마지막 문단이 비었을 때 생기는 앞뒤 빈 줄도 뗀다.
     */
    private static String clean(String text) {
        return text.replaceAll("\r\n?", "\n").replaceAll("[\\x00-\\x08\\x0B-\\x1F]", "").strip();
    }

    /** HWPX는 zip의 mimetype 항목이 HWPX를 가리킨다. 아니면(docx 등) 지원하지 않는 형식이다. 항목은 앞 64바이트만 읽는다. */
    private static void requireHwpxMimetype(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry entry = zip.getEntry(ZipEntryName.MineType);
            if (entry == null) {
                throw new CustomException(StudyErrorCode.UNSUPPORTED_FILE);
            }
            try (InputStream in = zip.getInputStream(entry)) {
                String mimetype = new String(in.readNBytes(MIMETYPE_LIMIT), StandardCharsets.UTF_8).strip();
                if (!MineTypes.HWPX.equals(mimetype)) {
                    throw new CustomException(StudyErrorCode.UNSUPPORTED_FILE);
                }
            }
        }
    }
}
