package dev.iamrat.study.support.error;

import dev.iamrat.core.global.error.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum StudyErrorCode implements ErrorCode {

    SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "학습 자료를 찾을 수 없습니다"),
    EVIDENCE_NOT_IN_SOURCE(HttpStatus.BAD_REQUEST, "근거는 자료에 있는 문장을 그대로 옮겨야 합니다"),
    TEXT_TOO_LONG(HttpStatus.UNPROCESSABLE_ENTITY, "글자가 너무 많아요. 60만 자(300쪽 분량)까지 올릴 수 있어요"),
    DAILY_UPLOAD_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "오늘은 문서를 20개까지 올릴 수 있어요. 내일 다시 올려 주세요");

    private final HttpStatus httpStatus;
    private final String message;
}
