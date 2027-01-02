package com.zari.payment.presentation;

import com.zari.payment.application.DepositChargeConfirmInfo;
import com.zari.payment.domain.ChargeStatus;
import com.zari.payment.domain.PaymentMethod;

/** 충전 승인 응답. balance는 이 충전이 반영된 직후의 잔액이다. */
public record DepositChargeConfirmResponse(
        Long chargeId,
        String chargeNumber,
        ChargeStatus status,
        PaymentMethod method,
        long chargedAmount,
        long balance) {

    static DepositChargeConfirmResponse from(DepositChargeConfirmInfo info) {
        return new DepositChargeConfirmResponse(
                info.chargeId(),
                info.chargeNumber(),
                info.status(),
                info.method(),
                info.chargedAmount(),
                info.balance());
    }
}
