package dev.iamrat.study.infrastructure.extract;

import java.util.ArrayList;
import java.util.List;

/** 한글 문서에서 글자로 옮기지 못한 개체를 알림 문장으로 바꾼다. */
final class ObjectNotes {

    private ObjectNotes() {
    }

    static List<String> of(int tables, int pictures) {
        List<String> notes = new ArrayList<>();
        if (tables > 0) {
            notes.add("표 " + tables + "개는 줄글로 풀렸어요");
        }
        if (pictures > 0) {
            notes.add("그림 " + pictures + "개는 빠졌어요");
        }
        return notes;
    }
}
