package dev.iamrat.study.infrastructure.extract;

import java.util.List;

/** 파일에서 뽑은 글자와, 뽑으며 놓친 것(한 줄에 하나). */
public record ExtractedText(String text, List<String> notes) {
}
