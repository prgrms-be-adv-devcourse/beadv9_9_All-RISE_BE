package com.zari.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum CommonErrorCode implements ErrorCode {

    // 1, 2번은 토큰 오류용으로 예약한다. 프론트 client.ts가 이미 이 번호로 문구를 띄운다.
    // 인증 방식이 정해지면 회원 담당이 추가한다.
    //   1: 만료된 토큰 (재발급 대상)
    //   2: 유효하지 않은 토큰

    INVALID_PARAMETER(11, HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요."),
    DATA_NOT_FOUND(12, HttpStatus.NOT_FOUND, "요청한 정보를 찾을 수 없어요."),
    DATA_DUPLICATED(13, HttpStatus.CONFLICT, "이미 등록된 항목이에요."),
    NO_PERMISSION(14, HttpStatus.FORBIDDEN, "이 작업을 할 권한이 없어요."),
    INVALID_STATE(15, HttpStatus.CONFLICT, "현재 상태에서는 이 작업을 진행할 수 없어요."),
    INVALID_REQUEST(101, HttpStatus.BAD_REQUEST, "요청 내용을 다시 확인해 주세요."),
    SERVER_ERROR(500, HttpStatus.INTERNAL_SERVER_ERROR, "서비스에 문제가 생겼어요. 잠시 후 다시 시도해 주세요."),
    AUTHENTICATION_FAILED(501, HttpStatus.UNAUTHORIZED, "인증에 실패했어요. 로그인 정보를 확인해 주세요.");

    private final int errNo;
    private final HttpStatus status;
    private final String message;
}
