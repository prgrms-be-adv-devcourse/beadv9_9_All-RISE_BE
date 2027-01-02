package com.zari.payment.application;

import com.zari.payment.domain.ChargeStatus;
import com.zari.payment.domain.DepositCharge;
import com.zari.payment.domain.PaymentMethod;
import com.zari.payment.domain.WalletTransaction;

/** 충전 승인 결과. 금액 단위는 원이고, balance는 이 충전이 반영된 직후의 잔액이다. */
public record DepositChargeConfirmInfo(
        Long chargeId,
        String chargeNumber,
        ChargeStatus status,
        PaymentMethod method,
        long chargedAmount,
        long balance) {

    static DepositChargeConfirmInfo of(DepositCharge charge, WalletTransaction transaction) {
        return new DepositChargeConfirmInfo(
                charge.getId(),
                charge.getChargeNumber(),
                charge.getStatus(),
                charge.getPaymentMethod(),
                transaction.getAmount(),
                transaction.getBalanceAfter());
    }
}
