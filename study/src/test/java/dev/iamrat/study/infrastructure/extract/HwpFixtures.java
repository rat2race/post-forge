package dev.iamrat.study.infrastructure.extract;

import java.io.ByteArrayOutputStream;
import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.ParagraphListInterface;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.ControlHeader;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.control.ControlType;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.header.HeaderFooterApplyPage;
import kr.dogfoot.hwplib.object.bodytext.control.table.Row;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.object.bodytext.paragraph.text.HWPCharControlExtend;
import kr.dogfoot.hwplib.object.bodytext.paragraph.text.HWPCharControlInline;
import kr.dogfoot.hwplib.tool.blankfilemaker.BlankFileMaker;
import kr.dogfoot.hwplib.writer.HWPWriter;

/** 테스트용 HWP. 빈 문서에 글자와 개체를 넣는다. */
final class HwpFixtures {

    private HwpFixtures() {
    }

    static byte[] withText(String text) throws Exception {
        HWPFile hwp = BlankFileMaker.make();
        Paragraph paragraph = hwp.getBodyText().getSectionList().get(0).getParagraph(0);
        if (paragraph.getText() == null) {
            paragraph.createText();
        }
        paragraph.getText().addString(text);
        return toBytes(hwp);
    }

    /**
     * 글자로 옮기기 까다로운 것을 모은 문서. 위에서부터 첫 문단에 단 머리말, 문장 한가운데 글자 없는 개체(책갈피),
     * 줄 바꿈·탭, 하이픈·묶음 빈칸·고정폭 빈칸, 2x2 표와 그 다음 문단이다.
     */
    static byte[] withLayout() throws Exception {
        HWPFile hwp = BlankFileMaker.make();
        Section body = hwp.getBodyText().getSectionList().get(0);

        Paragraph first = body.getParagraph(0);
        first.getText().addExtendCharForHeader();
        ControlHeader header = (ControlHeader) first.addNewControl(ControlType.Header);
        header.getHeader().setApplyPage(HeaderFooterApplyPage.BothPage);
        paragraph(header.getParagraphList(), "머리말 텍스트");

        paragraph(body, "첫 문단 문장이다.");

        Paragraph sentence = paragraph(body, "격리 수준은 ");
        HWPCharControlExtend bookmark = sentence.getText().addNewExtendControlChar();
        bookmark.setCode(22);
        bookmark.setAddition(new byte[12]);
        sentence.addNewControl(ControlType.Bookmark);
        sentence.getText().addString("트랜잭션이 서로의 변경을 얼마나 보는지 정한다.");

        Paragraph lines = paragraph(body, "앞줄");
        lines.getText().addNewCharControlChar().setCode(10);
        lines.getText().addString("뒷줄");
        HWPCharControlInline tab = lines.getText().addNewInlineControlChar();
        tab.setCode(9);
        tab.setAddition(new byte[12]);
        lines.getText().addString("탭뒤");

        Paragraph blanks = paragraph(body, "가");
        for (int code : new int[] {24, 30, 31}) {
            blanks.getText().addNewCharControlChar().setCode(code);
            blanks.getText().addString("나");
        }

        Paragraph holder = body.addNewParagraph();
        holder.createText();
        holder.getText().addExtendCharForTable();
        ControlTable table = (ControlTable) holder.addNewControl(ControlType.Table);
        for (String[] cells : new String[][] {{"이름", "나이"}, {"홍길동", "20"}}) {
            Row row = table.addNewRow();
            for (String cell : cells) {
                paragraph(row.addNewCell().getParagraphList(), cell);
            }
        }
        paragraph(body, "표 다음 문단이다.");

        return toBytes(hwp);
    }

    /** 가운데 칸이 글자 없는 1x3 표. 그 칸의 문단은 글자 기록(ParaText) 없이 만든다. hwplib도 빈 칸 문단을 이렇게 만든다. */
    static byte[] withBlankTableCell() throws Exception {
        HWPFile hwp = BlankFileMaker.make();
        Section body = hwp.getBodyText().getSectionList().get(0);

        Paragraph holder = body.addNewParagraph();
        holder.createText();
        holder.getText().addExtendCharForTable();
        ControlTable table = (ControlTable) holder.addNewControl(ControlType.Table);
        Row row = table.addNewRow();
        paragraph(row.addNewCell().getParagraphList(), "가");
        row.addNewCell().getParagraphList().addNewParagraph();
        paragraph(row.addNewCell().getParagraphList(), "라");

        return toBytes(hwp);
    }

    private static Paragraph paragraph(ParagraphListInterface list, String text) throws Exception {
        Paragraph paragraph = list.addNewParagraph();
        paragraph.createText();
        paragraph.getText().addString(text);
        return paragraph;
    }

    private static byte[] toBytes(HWPFile hwp) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HWPWriter.toStream(hwp, out);
        return out.toByteArray();
    }
}
