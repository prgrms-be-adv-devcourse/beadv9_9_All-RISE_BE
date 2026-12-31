package com.zari.order.domain.exception;

import com.zari.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum OrderErrorCode implements ErrorCode {

    // 장바구니
    CART_NOT_FOUND(4001, HttpStatus.NOT_FOUND, "장바구니를 찾을 수 없어요."),
    CART_ITEM_NOT_FOUND(4002, HttpStatus.NOT_FOUND, "장바구니에 해당 좌석이 없어요."),
    CART_ITEM_DUPLICATED(4003, HttpStatus.CONFLICT, "이미 장바구니에 담긴 좌석이에요."),
    CART_ITEM_EXPIRED(4004, HttpStatus.CONFLICT, "좌석 선점 시간이 만료되었어요."),

    // 구매 수량
    SEAT_LIMIT_EXCEEDED(4005, HttpStatus.CONFLICT, "동일 회차는 최대 4석까지 예매할 수 있어요."),
    // 좌석 선점
    SEAT_HOLD_FAILED(4006, HttpStatus.CONFLICT, "좌석 선점에 실패했어요."),
    // 주문
    ORDER_NOT_FOUND(4010, HttpStatus.NOT_FOUND, "주문을 찾을 수 없어요."),
    ORDER_ITEM_NOT_FOUND(4011, HttpStatus.NOT_FOUND, "주문한 좌석을 찾을 수 없어요."),
    ORDER_EMPTY(4012, HttpStatus.BAD_REQUEST, "주문할 좌석을 선택해 주세요."),
    ORDER_ITEM_DUPLICATED(4013, HttpStatus.CONFLICT, "중복된 좌석이 포함되어 있어요."),
    ORDER_INVALID_STATUS(4014, HttpStatus.CONFLICT, "현재 주문 상태에서는 처리할 수 없어요."),
    ORDER_EXPIRED(4015, HttpStatus.CONFLICT, "주문 유효 시간이 만료되었어요."),
    ORDER_INVALID_PRICE(4016, HttpStatus.BAD_REQUEST, "유효하지 않은 주문 가격이에요."),
    ORDER_INVALID_HOLD(4017, HttpStatus.CONFLICT, "유효하지 않은 좌석 선점 정보입니다."),
    // 예매 가능 기간
    BOOKING_NOT_STARTED(4018, HttpStatus.CONFLICT, "아직 예매가 시작되지 않았어요."),
    BOOKING_CLOSED(4019, HttpStatus.CONFLICT, "예매가 종료되었어요."),
    // 주문 취소
    ORDER_ALREADY_CANCELED(4020, HttpStatus.CONFLICT, "이미 취소된 주문이에요."),
    ORDER_CANCEL_NOT_ALLOWED(4021, HttpStatus.CONFLICT, "취소할 수 없는 주문이에요."),

    // 멱등성
    IDEMPOTENCY_KEY_CONFLICT(4030, HttpStatus.CONFLICT, "동일한 요청 키로 다른 주문을 생성할 수 없어요.");

    private final int errNo;
    private final HttpStatus status;
    private final String message;
}
