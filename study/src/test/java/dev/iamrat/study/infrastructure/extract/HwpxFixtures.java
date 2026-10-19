package dev.iamrat.study.infrastructure.extract;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import kr.dogfoot.hwpxlib.object.HWPXFile;
import kr.dogfoot.hwpxlib.object.content.section_xml.ParaListCore;
import kr.dogfoot.hwpxlib.object.content.section_xml.SectionXMLFile;
import kr.dogfoot.hwpxlib.object.content.section_xml.enumtype.FieldType;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.Para;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.Run;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.T;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.ctrl.FootNote;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.object.Table;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.object.table.Tc;
import kr.dogfoot.hwpxlib.object.content.section_xml.paragraph.object.table.Tr;
import kr.dogfoot.hwpxlib.tool.blankfilemaker.BlankFileMaker;
import kr.dogfoot.hwpxlib.writer.HWPXWriter;

/** 테스트용 HWPX. 문단 속성 값은 hwpxlib 빈 문서의 첫 문단에서 그대로 가져왔다. */
final class HwpxFixtures {

    private HwpxFixtures() {
    }

    static byte[] withText(String text) throws Exception {
        return withParagraphs(text);
    }

    /** 빈 문서의 첫 문단 다음에 문단을 하나씩 더한다. 빈 문자열은 글자 없는 문단이다. */
    static byte[] withParagraphs(String... texts) throws Exception {
        HWPXFile hwpx = BlankFileMaker.make();
        for (String text : texts) {
            paragraph(hwpx.sectionXMLFileList().get(0)).addNewT().addText(text);
        }
        return HWPXWriter.toBytes(hwpx);
    }

    /**
     * 글자로 옮기기 까다로운 것을 모은 문서. 위에서부터 첫 문단, 줄 바꿈·탭, 문장 한가운데 글자 없는 개체(책갈피·각주 참조·필드),
     * 2x2 표를 든 문단, 그 다음 문단, 그림만 든 문단이다.
     */
    static byte[] withLayout() throws Exception {
        HWPXFile hwpx = BlankFileMaker.make();
        SectionXMLFile body = hwpx.sectionXMLFileList().get(0);

        paragraph(body).addNewT().addText("첫 문단 문장이다.");

        T lines = paragraph(body).addNewT();
        lines.addText("앞줄");
        lines.addNewLineBreak();
        lines.addText("뒷줄");
        lines.addNewTab();
        lines.addText("탭뒤");

        Run sentence = paragraph(body);
        sentence.addNewT().addText("격리 수준은 ");
        sentence.addNewCtrl().addNewBookmark().nameAnd("b1");
        sentence.addNewT().addText("트랜잭션이 ");
        FootNote note = sentence.addNewCtrl().addNewFootNote();
        note.numberAnd(1).suffixCharAnd(")").instIdAnd("100");
        note.createSubList();
        paragraph(note.subList()).addNewT().addText("각주 내용이다.");
        sentence.addNewT().addText("서로의 변경을 ");
        sentence.addNewCtrl().addNewFieldBegin().idAnd("f1").type(FieldType.HYPERLINK);
        sentence.addNewT().addText("얼마나 보는지");
        sentence.addNewCtrl().addNewFieldEnd().beginIDRefAnd("f1");
        sentence.addNewT().addText(" 정한다.");

        Run holder = paragraph(body);
        Table table = holder.addNewTable();
        for (String[] cells : new String[][] {{"이름", "나이"}, {"홍길동", "20"}}) {
            Tr row = table.addNewTr();
            for (String cell : cells) {
                Tc tc = row.addNewTc();
                tc.createSubList();
                paragraph(tc.subList()).addNewT().addText(cell);
            }
        }

        paragraph(body).addNewT().addText("표 다음 문단이다.");
        paragraph(body).addNewPicture();

        return HWPXWriter.toBytes(hwpx);
    }

    /** 구역이 둘인 문서. 구역 파일(section1.xml)을 목록에 올려야 hwpxlib이 쓰고 읽는다. */
    static byte[] withTwoSections(String first, String second) throws Exception {
        HWPXFile hwpx = BlankFileMaker.make();
        paragraph(hwpx.sectionXMLFileList().get(0)).addNewT().addText(first);
        SectionXMLFile next = hwpx.sectionXMLFileList().addNew();
        hwpx.contentHPFFile().manifest().addNew().idAnd("section1").hrefAnd("Contents/section1.xml").mediaType("application/xml");
        hwpx.contentHPFFile().spine().addNew().idref("section1");
        paragraph(next).addNewT().addText(second);
        return HWPXWriter.toBytes(hwpx);
    }

    /**
     * 문자 참조로 CR·LF와 제어 문자(0x01, 0x1B)를 심은 문서. 제어 문자는 XML 1.1에서만 쓸 수 있어서 구역 파일 선언을 1.1로 고친다.
     * 글자로 심으면 파서가 CR을 줄바꿈으로 바꾸고 제어 문자는 거절해서, hwpxlib으로는 이 글자를 만들 수 없다.
     */
    static byte[] withControlCharacters() throws Exception {
        return rewriteSections(withText("MARKER"), xml -> xml
            .replaceFirst("version=\"1.0\"", "version=\"1.1\"")
            .replace("MARKER", "가&#13;&#10;나&#13;다&#1;라&#27;마"));
    }

    /** 섹션 XML에 외부 엔티티를 심는다. 엔티티가 풀리면 /etc/hosts 내용이 글자로 나온다. */
    static byte[] withExternalEntity(String marker) throws Exception {
        return rewriteSections(withText(marker), xml -> injectEntity(xml, marker));
    }

    /** 올바른 zip이지만 HWPX는 아닌 파일. mimetype이 null이면 mimetype 항목 없이 만든다. */
    static byte[] zipWithMimetype(String mimetype) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            if (mimetype != null) {
                zip.putNextEntry(new ZipEntry("mimetype"));
                zip.write(mimetype.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("<w:document/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    private static Run paragraph(ParaListCore list) {
        Para para = list.addNewPara();
        para.idAnd(String.valueOf(list.countOfPara())).paraPrIDRefAnd("3").styleIDRefAnd("0").pageBreakAnd(false).columnBreakAnd(false).merged(false);
        Run run = para.addNewRun();
        run.charPrIDRef("0");
        return run;
    }

    /** hwpxlib이 쓸 수 없는 XML을 만들려고 zip을 풀어 구역 파일(Contents/sectionN.xml)만 고쳐 다시 묶는다. */
    private static byte[] rewriteSections(byte[] hwpx, UnaryOperator<String> edit) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(hwpx));
             ZipOutputStream zip = new ZipOutputStream(out)) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                byte[] data = in.readAllBytes();
                if (entry.getName().matches("Contents/section\\d+\\.xml")) {
                    data = edit.apply(new String(data, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
                }
                zip.putNextEntry(new ZipEntry(entry.getName()));
                zip.write(data);
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private static String injectEntity(String xml, String marker) {
        String doctype = "<!DOCTYPE sec [<!ENTITY leak SYSTEM \"file:///etc/hosts\">]>";
        String withDoctype = xml.startsWith("<?xml")
            ? xml.replaceFirst("\\?>", "?>" + doctype)
            : doctype + xml;
        return withDoctype.replace(marker, marker + "&leak;");
    }
}
