package dev.iamrat.study.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 사용자의 답과 문서의 정답 용어를 비교한다. LLM을 쓰지 않는다.
 * 문서에 나온 용어가 아닌 답(동의어·약어·다른 표기)은 틀리다.
 */
public final class AnswerMatcher {

    private AnswerMatcher() {
    }

    /**
     * NFKC로 맞추고 공백을 모두 지운 뒤 소문자로 바꾼다. 한글 PDF에서 글자 사이 공백이 어긋나도 같은 용어로 본다.
     * NFKC라서 전각 영문·숫자(ＭＶＣＣ)도 보통 글자로 본다. 그런 정답은 키보드로 칠 수 없다.
     */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
            .replaceAll("[\\s\\p{Z}]+", "")
            .toLowerCase(Locale.ROOT);
    }

    public static boolean matches(String input, String answer) {
        String expected = normalize(answer);
        return !expected.isEmpty() && normalize(input).equals(expected);
    }
}
