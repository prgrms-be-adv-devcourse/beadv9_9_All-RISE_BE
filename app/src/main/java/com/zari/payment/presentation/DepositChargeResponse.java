package com.zari.payment.presentation;

import com.zari.payment.application.DepositChargeInfo;

/** 충전 요청 응답. 프론트가 이 값으로 토스 결제창을 연다. */
public record DepositChargeResponse(
        Long chargeId, String chargeNumber, long amount, String orderName, String customerKey) {

    private static final String ORDER_NAME = "Zari 예치금 충전";

    static DepositChargeResponse from(DepositChargeInfo info) {
        return new DepositChargeResponse(
                info.chargeId(),
                info.chargeNumber(),
                info.amount(),
                ORDER_NAME,
                info.customerKey());
    }
}
