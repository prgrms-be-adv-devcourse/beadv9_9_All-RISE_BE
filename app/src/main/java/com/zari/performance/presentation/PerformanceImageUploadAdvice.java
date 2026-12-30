package com.zari.performance.presentation;

import com.zari.common.response.ApiResponse;
import com.zari.performance.domain.PerformanceImageErrorCode;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

// multipart 용량 초과는 컨트롤러가 선택되기 전에 발생한다.
@Order(0)
@RestControllerAdvice
class PerformanceImageUploadAdvice {
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
    ApiResponse<Void> tooLarge() {
        var error = PerformanceImageErrorCode.FILE_TOO_LARGE;
        return ApiResponse.fail(error.getErrNo(), error.getMessage());
    }
}
