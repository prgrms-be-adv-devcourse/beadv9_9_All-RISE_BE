package com.zari.user.domain;

import com.zari.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum UserErrorCode implements ErrorCode {

    // 10XX: 회원가입
    EMAIL_DUPLICATED(1001, HttpStatus.CONFLICT, "이미 가입된 이메일이에요."),
    PHONE_DUPLICATED(1002, HttpStatus.CONFLICT, "이미 가입된 휴대폰 번호예요.");

    private final int errNo;
    private final HttpStatus status;
    private final String message;
}
