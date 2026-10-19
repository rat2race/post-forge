package dev.iamrat.study.infrastructure.extract;

import java.io.UnsupportedEncodingException;
import java.nio.file.Path;
import java.util.List;
import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.Control;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.control.gso.ControlPicture;
import kr.dogfoot.hwplib.object.bodytext.control.table.Cell;
import kr.dogfoot.hwplib.object.bodytext.control.table.Row;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.object.bodytext.paragraph.ParagraphList;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.dogfoot.hwplib.tool.objectfinder.ControlFinder;
import kr.dogfoot.hwplib.tool.textextractor.ForParagraph;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractMethod;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractOption;
import kr.dogfoot.hwplib.tool.textextractor.paraHead.ParaHeadMaker;

/**
 * HWP(5.x)의 글자를 뽑는다. 탭·줄 바꿈은 살리고, 표는 칸을 탭으로 줄을 줄바꿈으로 나눈 줄글로 푼다.
 * 변환 프로세스(ExtractMain) 안에서만 부른다.
 */
final class HwpText {

    private HwpText() {
    }

    static ExtractedText read(Path file) throws Exception {
        HWPFile hwp = HWPReader.fromFile(file.toFile());
        List<Control> tables = ControlFinder.find(hwp, (control, paragraph, section) -> control instanceof ControlTable);
        tables.forEach(table -> separateCells((ControlTable) table));
        int pictures = ControlFinder.find(hwp, (control, paragraph, section) -> control instanceof ControlPicture).size();
        return new ExtractedText(extract(hwp), ObjectNotes.of(tables.size(), pictures));
    }

    /**
     * 개체 글(표·머리말·각주·글상자)은 문단 글 뒤로 보낸다. 글자 없는 개체(책갈피·하이퍼링크)가 문장 한가운데를 끊지 않게 하려는 것이다.
     * 그 글 뒤와 구역의 마지막 문단 뒤에는 줄바꿈이 없어서, hwplib 문서 단위 추출 대신 문단마다 불러 줄바꿈으로 맺는다.
     * ponytail: 한 문단에 개체 글이 여럿이면(각주 둘, 글상자 둘 등) 서로 붙는다. 각주·글상자 목록의 마지막 문단 끝에도 separateCells처럼 줄바꿈을 덧붙인다.
     */
    private static String extract(HWPFile hwp) throws UnsupportedEncodingException {
        TextExtractOption option = new TextExtractOption(TextExtractMethod.AppendControlTextAfterParagraphText);
        // 문단 글자 가운데 이 옵션이 내는 제어 문자는 탭(9)·줄 바꿈(10)·하이픈(24, '_' 한 글자)뿐이고, 문단 끝(13)·빈칸(30, 31) 등은 아무것도 내지 않는다.
        // ponytail: 하이픈은 '_'로 나오고 두 빈칸은 사라진다. 바꾸려면 표 칸·글상자·머리말 안까지 모든 문단의 글자를 돌아야 한다.
        option.setWithControlChar(true);
        ParaHeadMaker heads = new ParaHeadMaker(hwp);
        StringBuilder text = new StringBuilder();
        for (Section section : hwp.getBodyText().getSectionList()) {
            heads.startSection(section);
            for (Paragraph paragraph : section) {
                ForParagraph.extract(paragraph, ForParagraph.ParaStart, ForParagraph.ParaEnd, true, option, heads, text);
                if (text.length() > 0 && text.charAt(text.length() - 1) != '\n') {
                    text.append('\n');
                }
            }
            heads.endSection();
        }
        return text.toString().strip();
    }

    /** 칸 글 끝에 구분 글자를 덧붙인다. 한 줄의 마지막 칸은 줄바꿈, 나머지는 탭이다. 읽어 온 문서(메모리)만 바꾸고 파일에는 쓰지 않는다. */
    private static void separateCells(ControlTable table) {
        for (Row row : table.getRowList()) {
            List<Cell> cells = row.getCellList();
            for (int i = 0; i < cells.size(); i++) {
                appendToLastParagraph(cells.get(i).getParagraphList(), i < cells.size() - 1 ? '\t' : '\n');
            }
        }
    }

    private static void appendToLastParagraph(ParagraphList paragraphs, char separator) {
        if (paragraphs.getParagraphCount() == 0) {
            return;
        }
        Paragraph last = paragraphs.getParagraph(paragraphs.getParagraphCount() - 1);
        if (last.getText() == null) {
            last.createText();
        }
        // addString은 쓰지 않는다. 읽어 온 문단 끝(0x0d)을 일반 글자로 바꿔서 \r이 글에 섞인다.
        last.getText().addNewNormalChar().setCode(separator);
    }
}
