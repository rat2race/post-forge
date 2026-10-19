package dev.iamrat.core.study;

/** LLM이 낸 문제 초안. answer는 evidence 안의 정답 용어, evidence는 자료에서 그대로 옮긴 문장이어야 한다. */
public record QuestionDraft(String question, String answer, String evidence) {
}
