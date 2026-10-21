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
    TEXT_TOO_LONG(HttpStatus.UNPROCESSABLE_CONTENT, "글자가 너무 많아요. 60만 자(300쪽 분량)까지 올릴 수 있어요"),
    DAILY_UPLOAD_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "오늘은 문서를 20개까지 올릴 수 있어요. 내일 다시 올려 주세요"),
    UNSUPPORTED_FILE(HttpStatus.BAD_REQUEST, "PDF·HWP·HWPX·TXT·MD 파일만 올릴 수 있어요"),
    FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "파일은 20MB까지 올릴 수 있어요"),
    TOO_MANY_PAGES(HttpStatus.UNPROCESSABLE_CONTENT, "PDF는 300쪽까지 올릴 수 있어요"),
    UNREADABLE_FILE(HttpStatus.UNPROCESSABLE_CONTENT, "이 파일은 읽을 수 없어요. 암호가 걸렸거나 손상됐을 수 있어요. 텍스트 붙여넣기를 써 주세요"),
    CONVERSION_TIMEOUT(HttpStatus.UNPROCESSABLE_CONTENT, "변환이 30초를 넘어 멈췄어요. 쪽수를 줄이거나 텍스트 붙여넣기를 써 주세요"),
    CONVERSION_MEMORY_LIMIT(HttpStatus.UNPROCESSABLE_CONTENT, "파일을 풀어 보니 너무 커서 멈췄어요. 텍스트 붙여넣기를 써 주세요"),
    CONVERSION_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "다른 파일을 변환하는 중이에요. 잠시 뒤 다시 올려 주세요"),
    NO_TEXT_FOUND(HttpStatus.UNPROCESSABLE_CONTENT, "파일에서 글자를 찾지 못했어요. 스캔한 이미지라면 글자를 읽을 수 없어요"),
    QUESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다"),
    ALREADY_SOLVED(HttpStatus.CONFLICT, "이미 맞힌 문제예요");

    private final HttpStatus httpStatus;
    private final String message;
}
