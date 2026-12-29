package com.zari.performance.domain;

import com.zari.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PerformanceImageErrorCode implements ErrorCode {
    INVALID_FILE(2011, HttpStatus.BAD_REQUEST, "비어 있지 않은 이미지 파일 한 장을 선택해 주세요."),
    FILE_TOO_LARGE(2012, HttpStatus.CONTENT_TOO_LARGE, "파일은 5MB까지 업로드할 수 있습니다."),
    INVALID_FORMAT(2013, HttpStatus.BAD_REQUEST, "확장자와 내용이 일치하는 JPG, JPEG, PNG 이미지만 허용됩니다."),
    UPLOAD_FAILED(2014, HttpStatus.SERVICE_UNAVAILABLE, "이미지를 저장하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    TOO_MANY_PIXELS(2015, HttpStatus.BAD_REQUEST, "이미지 해상도를 2,500만 픽셀 이하로 줄여 주세요."),
    INVALID_IMAGE_KEY(2016, HttpStatus.BAD_REQUEST, "본인이 업로드한 이미지를 선택해 주세요."),
    VERIFICATION_FAILED(2017, HttpStatus.SERVICE_UNAVAILABLE, "이미지를 확인할 수 없습니다. 잠시 후 다시 시도해 주세요.");

    private final int errNo;
    private final HttpStatus status;
    private final String message;
}
