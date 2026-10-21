package dev.iamrat.support.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.iamrat.core.global.dto.ErrorResponse;
import dev.iamrat.core.global.error.CommonErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import java.io.IOException;
import java.sql.SQLException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@ExtendWith(OutputCaptureExtension.class)
class ExceptionResponseHandlerTest {

    private final ExceptionResponseHandler handler = new ExceptionResponseHandler();

    @Test
    @DisplayName("예외 응답 핸들러는 가장 낮은 우선순위의 전역 Advice로 등록된다")
    void handler_isLowestPrecedenceRestControllerAdvice() {
        assertThat(ExceptionResponseHandler.class.isAnnotationPresent(RestControllerAdvice.class)).isTrue();
        assertThat(ExceptionResponseHandler.class.getAnnotation(Order.class).value())
            .isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }

    @Test
    @DisplayName("CustomException은 ErrorCode의 상태와 코드를 응답으로 변환한다")
    void handleCustomException_returnsErrorCodeResponse() {
        CustomException exception = new CustomException(CommonErrorCode.TOO_MANY_REQUESTS);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/study/sources");

        ResponseEntity<ErrorResponse> response = handler.handleCustomException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(429);
        assertThat(response.getBody().getError()).isEqualTo("TOO_MANY_REQUESTS");
        assertThat(response.getBody().getMessage()).isEqualTo("요청이 너무 많습니다. 잠시 후 다시 시도해주세요");
    }

    @Test
    @DisplayName("요청 검증 실패는 field validation map을 포함한다")
    void handleValidationException_returnsValidationErrorResponse() throws Exception {
        MethodParameter parameter = new MethodParameter(
            ExceptionResponseHandlerTest.class.getDeclaredMethod("validatedMethod", String.class),
            0
        );
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "message", "must not be blank"));

        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ErrorResponse> response = handler.handleValidationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getError()).isEqualTo("VALIDATION_ERROR");
        assertThat(response.getBody().getValidation()).containsEntry("message", "must not be blank");
    }

    @Test
    @DisplayName("요청 검증 실패 로그에는 필드 이름과 위반 코드만 남기고 사용자가 보낸 값(비밀번호 등)은 남기지 않는다")
    void handleValidationException_doesNotLogRejectedValue(CapturedOutput output) throws Exception {
        MethodParameter parameter = new MethodParameter(
            ExceptionResponseHandlerTest.class.getDeclaredMethod("validatedMethod", String.class),
            0
        );
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "password", "leakpw1234", false,
            new String[] {"Pattern.request.password", "Pattern"}, null, "비밀번호 형식이 아닙니다"));

        handler.handleValidationException(new MethodArgumentNotValidException(parameter, bindingResult));

        assertThat(output).contains("password").contains("Pattern").doesNotContain("leakpw1234");
    }

    @Test
    @DisplayName("무결성 위반 로그에는 제약 이름과 SQLState만 남기고 충돌한 값(이메일 등)은 남기지 않는다")
    void handleDataIntegrityViolationException_logsConstraintNameOnly(CapturedOutput output) {
        SQLException sql = new SQLException(
            "ERROR: duplicate key value violates unique constraint \"uk_accounts_email\"\n  Detail: Key (email)=(leak@example.com) already exists.",
            "23505");
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
            "could not execute statement; Key (email)=(leak@example.com)", new RuntimeException("wrapped", sql));

        handler.handleDataIntegrityViolationException(exception);

        assertThat(output).contains("uk_accounts_email").contains("23505").doesNotContain("leak@example.com");
    }

    @Test
    @DisplayName("읽을 수 없는 본문 로그에는 본문 조각을 남기지 않는다")
    void handleHttpMessageNotReadableException_doesNotLogBodyFragment(CapturedOutput output) {
        HttpMessageNotReadableException exception = new HttpMessageNotReadableException(
            "JSON parse error: Unrecognized token 'leakpw1234': was expecting (JSON String, Number, Array, Object)",
            new MockHttpInputMessage(new byte[0])
        );

        handler.handleHttpMessageNotReadableException(exception);

        assertThat(output).doesNotContain("leakpw1234");
    }

    @Test
    @DisplayName("없는 정적 리소스는 500이 아니라 404로 응답한다")
    void handleNoResourceFoundException_returnsNotFound() {
        NoResourceFoundException exception = new NoResourceFoundException(HttpMethod.GET, "/favicon.ico", "favicon.ico");

        ResponseEntity<ErrorResponse> response = handler.handleNoResourceFoundException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError()).isEqualTo("RESOURCE_NOT_FOUND");
    }

    @Test
    @DisplayName("DB 무결성 제약조건 위반은 409로 응답한다")
    void handleDataIntegrityViolationException_returnsConflict() {
        DataIntegrityViolationException exception = new DataIntegrityViolationException("duplicate key");

        ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getError()).isEqualTo("DATA_INTEGRITY_VIOLATION");
        assertThat(response.getBody().getMessage()).isEqualTo("데이터 무결성 제약조건을 위반했습니다");
    }

    @Test
    @DisplayName("낙관적 락 충돌은 409로 응답한다")
    void handleOptimisticLockingFailureException_returnsConflict() {
        OptimisticLockingFailureException exception = new OptimisticLockingFailureException("stale account row");

        ResponseEntity<ErrorResponse> response = handler.handleOptimisticLockingFailureException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getError()).isEqualTo("CONCURRENT_MODIFICATION");
        assertThat(response.getBody().getMessage()).isEqualTo("동시에 변경된 데이터입니다. 다시 조회 후 시도해주세요");
    }

    @Test
    @DisplayName("읽을 수 없는 요청 본문은 400 INVALID_INPUT으로 응답한다")
    void handleHttpMessageNotReadableException_returnsBadRequest() {
        HttpMessageNotReadableException exception = new HttpMessageNotReadableException(
            "malformed json",
            new MockHttpInputMessage(new byte[0])
        );

        ResponseEntity<ErrorResponse> response = handler.handleHttpMessageNotReadableException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().getMessage()).isEqualTo("잘못된 입력입니다");
    }

    @Test
    @DisplayName("경로 변수 타입 변환 실패 로그에는 변수 이름과 기대 타입만 남기고 보낸 값은 남기지 않는다")
    void handleMethodArgumentTypeMismatchException_doesNotLogValue(CapturedOutput output) throws Exception {
        MethodParameter parameter = new MethodParameter(
            ExceptionResponseHandlerTest.class.getDeclaredMethod("validatedMethod", String.class),
            0
        );
        MethodArgumentTypeMismatchException exception = new MethodArgumentTypeMismatchException(
            "private-token-123", Long.class, "sourceId", parameter, new NumberFormatException("For input string: \"private-token-123\"")
        );

        handler.handleMethodArgumentTypeMismatchException(exception);

        assertThat(output).contains("sourceId").contains("Long").doesNotContain("private-token-123");
    }

    @Test
    @DisplayName("경로 변수 타입 변환 실패는 400 INVALID_INPUT으로 응답한다")
    void handleMethodArgumentTypeMismatchException_returnsBadRequest() throws Exception {
        MethodParameter parameter = new MethodParameter(
            ExceptionResponseHandlerTest.class.getDeclaredMethod("validatedMethod", String.class),
            0
        );
        MethodArgumentTypeMismatchException exception = new MethodArgumentTypeMismatchException(
            "abc", Long.class, "postId", parameter, new NumberFormatException("abc")
        );

        ResponseEntity<ErrorResponse> response = handler.handleMethodArgumentTypeMismatchException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
    }

    @Test
    @DisplayName("requiredType이 없는 타입 변환 실패도 NPE 없이 400으로 응답한다")
    void handleMethodArgumentTypeMismatchException_withNullRequiredType_returnsBadRequest() throws Exception {
        MethodParameter parameter = new MethodParameter(
            ExceptionResponseHandlerTest.class.getDeclaredMethod("validatedMethod", String.class),
            0
        );
        MethodArgumentTypeMismatchException exception = new MethodArgumentTypeMismatchException(
            "abc", null, "postId", parameter, new IllegalArgumentException("abc")
        );

        ResponseEntity<ErrorResponse> response = handler.handleMethodArgumentTypeMismatchException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
    }

    @Test
    @DisplayName("필수 요청 파라미터 누락은 400 INVALID_INPUT으로 응답한다")
    void handleMissingServletRequestParameterException_returnsBadRequest() {
        MissingServletRequestParameterException exception =
            new MissingServletRequestParameterException("page", "int");

        ResponseEntity<ErrorResponse> response = handler.handleMissingServletRequestParameterException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
    }

    @Test
    @DisplayName("multipart 상한을 넘은 요청은 413 PAYLOAD_TOO_LARGE로 응답한다")
    void handleMaxUploadSizeExceeded_returnsPayloadTooLarge() {
        ResponseEntity<ErrorResponse> response = handler.handleMaxUploadSizeExceeded(
            new MaxUploadSizeExceededException(20L * 1024 * 1024));

        assertThat(response.getStatusCode().value()).isEqualTo(413);
        assertThat(response.getBody().getError()).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    @Test
    @DisplayName("multipart 파트가 없으면 400 INVALID_INPUT으로 응답한다")
    void handleMissingServletRequestPart_returnsBadRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleMissingServletRequestPart(
            new MissingServletRequestPartException("file"));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
    }

    @Test
    @DisplayName("깨진 multipart 본문은 400 INVALID_INPUT으로 응답한다")
    void handleMultipartException_returnsBadRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleMultipartException(
            new MultipartException("Failed to parse multipart servlet request", new IOException("no multipart boundary")));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getError()).isEqualTo("INVALID_INPUT");
    }

    @Test
    @DisplayName("IOException은 500 INTERNAL_SERVER_ERROR로 응답한다")
    void handleIOException_returnsInternalServerError() {
        IOException exception = new IOException("connection reset");

        ResponseEntity<ErrorResponse> response = handler.handleIOException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(500);
        assertThat(response.getBody().getError()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("서버 오류가 발생했습니다");
    }

    @Test
    @DisplayName("처리되지 않은 예외는 최종적으로 500 INTERNAL_SERVER_ERROR로 응답한다")
    void handleException_returnsInternalServerErrorFallback() {
        IllegalStateException exception = new IllegalStateException("unexpected");

        ResponseEntity<ErrorResponse> response = handler.handleException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError()).isEqualTo("INTERNAL_SERVER_ERROR");
    }

    @SuppressWarnings("unused")
    private void validatedMethod(String message) {
    }
}
