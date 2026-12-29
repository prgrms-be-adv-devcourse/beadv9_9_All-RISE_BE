package com.zari.seat.domain;

import com.zari.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SeatErrorCode implements ErrorCode {

    // 32XX: 회차 좌석 생성
    INVALID_SCHEDULE_SEAT_SPEC(3201, HttpStatus.BAD_REQUEST, "좌석 정보를 다시 확인해 주세요."),
    SCHEDULE_SEATS_ALREADY_CREATED(3202, HttpStatus.CONFLICT, "이미 다른 내용으로 좌석이 등록된 회차예요.");

    private final int errNo;
    private final HttpStatus status;
    private final String message;
}
