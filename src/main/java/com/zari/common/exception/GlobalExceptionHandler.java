package com.zari.common.exception;

import com.zari.common.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(
            BusinessException e, HttpServletRequest request) {
        log.debug("업무 오류 [{}]: {}", path(request), e.getMessage());
        ErrorCode code = e.getErrorCode();
        return respond(code.getStatus(), code.getErrNo(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidBody(
            MethodArgumentNotValidException e, HttpServletRequest request) {
        return invalidParameter(e.getBindingResult().getAllErrors(), request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidParameter(
            HandlerMethodValidationException e, HttpServletRequest request) {
        if (e.isForReturnValue()) {
            log.error("반환값 검증 실패 [{}]", path(request), e);
            return respond(CommonErrorCode.SERVER_ERROR);
        }
        return invalidParameter(e.getAllErrors(), request);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(
            Exception e, HttpServletRequest request) {
        log.warn("읽을 수 없는 요청 [{}]: {}", path(request), e.getMessage());
        return respond(CommonErrorCode.INVALID_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleOthers(Exception e, HttpServletRequest request) {
        if (e instanceof ErrorResponse errorResponse
                && errorResponse.getStatusCode().is4xxClientError()) {
            HttpStatusCode status = errorResponse.getStatusCode();
            log.warn("잘못된 요청 {} [{}]: {}", status.value(), path(request), e.getMessage());
            CommonErrorCode code = CommonErrorCode.INVALID_REQUEST;
            return ResponseEntity.status(status)
                    .headers(errorResponse.getHeaders())
                    .body(ApiResponse.fail(code.getErrNo(), code.getMessage()));
        }
        log.error("처리하지 못한 예외 [{}]", path(request), e);
        return respond(CommonErrorCode.SERVER_ERROR);
    }

    private ResponseEntity<ApiResponse<Void>> invalidParameter(
            List<? extends MessageSourceResolvable> errors, HttpServletRequest request) {
        CommonErrorCode code = CommonErrorCode.INVALID_PARAMETER;
        String message =
                errors.stream()
                        .map(MessageSourceResolvable::getDefaultMessage)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse(code.getMessage());
        log.debug("입력 값 오류 [{}]: {}", path(request), message);
        return respond(code.getStatus(), code.getErrNo(), message);
    }

    private ResponseEntity<ApiResponse<Void>> respond(ErrorCode code) {
        return respond(code.getStatus(), code.getErrNo(), code.getMessage());
    }

    private ResponseEntity<ApiResponse<Void>> respond(
            HttpStatusCode status, int errNo, String message) {
        return ResponseEntity.status(status).body(ApiResponse.fail(errNo, message));
    }

    private String path(HttpServletRequest request) {
        return request.getMethod() + " " + request.getRequestURI();
    }
}
