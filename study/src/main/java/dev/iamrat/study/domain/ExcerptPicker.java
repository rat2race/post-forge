package dev.iamrat.study.domain;

/**
 * LLM에 보낼 자료 글자를 고른다. 짧으면 그대로 보내고, 길면 문서 전체에서 고르게 떼어 잇는다.
 * 교재는 앞부분이 목차·머리말이라 앞에서만 자르면 쓸모없는 문제가 나온다.
 * 뗀 조각은 원문을 그대로 옮긴 것이라 원문 전체에 대한 근거 검증은 그대로 통한다.
 * ponytail: 문서가 아무리 길어도 문제는 최대 4,000자 안팎에서만 나온다(60만 자 문서의 1% 미만). 더 넓히려면 구간을 달리해 LLM을 여러 번 부르거나 사용자가 구간을 고르게 한다.
 */
public final class ExcerptPicker {

    /** 로컬 8B 모델의 문맥과 응답 시간 안에 두려는 상한. */
    public static final int LIMIT = 4_000;
    static final int PARTS = 8;
    static final String SEPARATOR = "\n\n";

    private ExcerptPicker() {
    }

    public static String pick(String content) {
        if (content.length() <= LIMIT) {
            return content;
        }
        int window = (LIMIT - SEPARATOR.length() * (PARTS - 1)) / PARTS;
        int stride = content.length() / PARTS;
        StringBuilder picked = new StringBuilder(LIMIT);
        for (int part = 0; part < PARTS; part++) {
            int start = startOfLine(content, part * stride, window / 2);
            int end = endOfSentence(content, start, Math.min(content.length(), start + window));
            if (!picked.isEmpty()) {
                picked.append(SEPARATOR);
            }
            picked.append(content, start, end);
        }
        return picked.toString();
    }

    /** 구간을 줄 처음에서 시작한다. maxShift 안에 줄바꿈이 없으면 그 자리에서 시작한다. */
    static int startOfLine(String content, int from, int maxShift) {
        if (from == 0) {
            return 0;
        }
        int newline = content.indexOf('\n', from);
        if (newline < 0 || newline - from > maxShift || newline + 1 >= content.length()) {
            return Character.isLowSurrogate(content.charAt(from)) ? from + 1 : from;
        }
        return newline + 1;
    }

    /** 구간을 뒤쪽 절반 안의 문장 끝에서 끝낸다. 없으면 그 자리에서 자르되 서로게이트 쌍을 가르지 않는다. */
    static int endOfSentence(String content, int start, int end) {
        if (end >= content.length()) {
            return content.length();
        }
        for (int i = end - 1; i > start + (end - start) / 2; i--) {
            char c = content.charAt(i);
            if (c == '\n' || c == '.' || c == '?' || c == '!') {
                return i + 1;
            }
        }
        return Character.isHighSurrogate(content.charAt(end - 1)) ? end - 1 : end;
    }
}
