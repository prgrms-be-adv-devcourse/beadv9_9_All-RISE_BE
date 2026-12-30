package com.zari.payment.application;

import com.zari.payment.domain.DepositCharge;

/** 충전 요청 결과. 금액 단위는 원이다. */
public record DepositChargeInfo(
        Long chargeId, String chargeNumber, long amount, String customerKey) {

    static DepositChargeInfo from(DepositCharge charge, String customerKey) {
        return new DepositChargeInfo(
                charge.getId(), charge.getChargeNumber(), charge.getAmount(), customerKey);
    }
}
