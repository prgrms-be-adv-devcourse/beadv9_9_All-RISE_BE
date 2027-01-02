package com.zari.payment.domain;

import com.zari.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum WalletErrorCode implements ErrorCode {
    CHARGE_REJECTED(5002, HttpStatus.BAD_REQUEST, "충전이 승인되지 않았습니다. 다시 시도해 주십시오."),
    // 돈이 이미 나갔을 수도 있어서 실패했다고 안내하지 않는다
    CHARGE_RESULT_UNKNOWN(5003, HttpStatus.BAD_GATEWAY, "충전 결과를 확인하지 못했습니다. 잠시 후 다시 확인해 주십시오.");

    private final int errNo;
    private final HttpStatus status;
    private final String message;
}
