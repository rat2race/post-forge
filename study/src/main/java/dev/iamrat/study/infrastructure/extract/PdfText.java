package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

/** PDF의 글자를 쪽마다 뽑는다. 변환 프로세스(ExtractMain) 안에서만 부른다. */
final class PdfText {

    static final int MAX_PAGES = 300;
    private static final int LISTED_PAGES = 10;

    private PdfText() {
    }

    static ExtractedText read(Path file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            int pages = document.getNumberOfPages();
            if (pages > MAX_PAGES) {
                throw new CustomException(StudyErrorCode.TOO_MANY_PAGES);
            }
            PDFTextStripper stripper = new PDFTextStripper();
            StringBuilder text = new StringBuilder();
            List<Integer> blankPages = new ArrayList<>();
            int images = 0;
            for (int page = 1; page <= pages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document).strip();
                if (pageText.isEmpty()) {
                    blankPages.add(page);
                } else {
                    text.append(pageText).append('\n');
                }
                images += imageCount(document.getPage(page - 1).getResources());
            }
            return new ExtractedText(text.toString(), notes(images, blankPages));
        } catch (InvalidPasswordException e) {
            throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
        }
    }

    // ponytail: 쪽에 바로 붙은 그림만 센다. 폼 XObject 안의 그림과 인라인 그림은 빠진다.
    private static int imageCount(PDResources resources) {
        if (resources == null) {
            return 0;
        }
        int count = 0;
        for (COSName name : resources.getXObjectNames()) {
            if (resources.isImageXObject(name)) {
                count++;
            }
        }
        return count;
    }

    private static List<String> notes(int images, List<Integer> blankPages) {
        List<String> notes = new ArrayList<>();
        if (images > 0) {
            notes.add("그림 " + images + "개는 빠졌어요");
        }
        if (!blankPages.isEmpty()) {
            notes.add(pageList(blankPages) + "은 글자를 읽지 못했어요. 스캔한 이미지일 수 있어요");
        }
        return notes;
    }

    private static String pageList(List<Integer> pages) {
        String shown = pages.stream().limit(LISTED_PAGES).map(String::valueOf).collect(Collectors.joining(", "));
        return pages.size() <= LISTED_PAGES ? shown + "쪽" : shown + "쪽 외 " + (pages.size() - LISTED_PAGES) + "쪽";
    }
}
