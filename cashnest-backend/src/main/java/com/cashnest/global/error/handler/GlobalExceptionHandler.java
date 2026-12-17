package com.cashnest.global.error.handler;

import com.cashnest.global.error.code.ExceptionCode;
import com.cashnest.global.error.code.SystemExceptionCode;
import com.cashnest.global.error.exception.BaseException;
import com.cashnest.global.response.FailResponse;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<FailResponse> handleBase(BaseException e) {
        ExceptionCode code = e.getExceptionCode();
        writeLog(code.getHttpStatus(), code.getCode(), e);
        return ResponseEntity.status(code.getHttpStatus()).body(FailResponse.of(code));
    }

    // Rethrow so the Security handlers decide 401 or 403. Without this the catch-all below answers 500.
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void rethrowSecurity(RuntimeException e) {
        throw e;
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<FailResponse> handleUnexpected(Exception e) {
        ExceptionCode code = SystemExceptionCode.INTERNAL_ERROR;
        writeLog(code.getHttpStatus(), code.getCode(), e);
        return ResponseEntity.status(code.getHttpStatus()).body(FailResponse.of(code));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FailResponse.Detail> details = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FailResponse.Detail(error.getField(), reasonOf(error)))
                .toList();
        writeLog(status, SystemExceptionCode.INVALID_INPUT.getCode(), e);
        return ResponseEntity.status(status).headers(headers)
                .body(FailResponse.of(SystemExceptionCode.INVALID_INPUT, details));
    }

    // The default message of a type conversion failure exposes Java type names, so use a fixed one.
    private String reasonOf(FieldError error) {
        return error.isBindingFailure()
                ? "형식이 올바르지 않습니다."
                : Objects.toString(error.getDefaultMessage(), "");
    }

    // All other Spring MVC standard exceptions pass through here. Keep the status, unify the body.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ExceptionCode code = systemCodeOf(status);
        writeLog(status, code.getCode(), e);
        return ResponseEntity.status(status).headers(headers).body(FailResponse.of(code));
    }

    private ExceptionCode systemCodeOf(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return SystemExceptionCode.INTERNAL_ERROR;
        }
        return switch (status.value()) {
            case 404 -> SystemExceptionCode.NOT_FOUND;
            case 405 -> SystemExceptionCode.METHOD_NOT_ALLOWED;
            default -> SystemExceptionCode.BAD_REQUEST;
        };
    }

    // 5xx: ERROR with stack trace, 404: INFO, other 4xx: WARN
    private void writeLog(HttpStatusCode status, String code, Exception e) {
        if (status.is5xxServerError()) {
            log.error("code={}", code, e);
        } else if (status.value() == 404) {
            log.info("code={}", code);
        } else {
            log.warn("code={}", code);
        }
    }
}
