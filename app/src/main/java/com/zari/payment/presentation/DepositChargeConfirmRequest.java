package com.zari.payment.presentation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 충전 승인 요청. chargeNumber에는 토스가 successUrl로 돌려준 orderId 값을 담는다. */
public record DepositChargeConfirmRequest(
        @NotBlank(message = "결제 키가 필요합니다.") @Size(max = 200, message = "결제 키가 올바르지 않습니다.")
                String paymentKey,
        @NotBlank(message = "충전 번호가 필요합니다.") String chargeNumber,
        @NotNull(message = "결제 금액이 필요합니다.") Long amount) {

    // 로그에 요청 객체가 찍혀도 결제 키가 보이지 않게 한다
    @Override
    public String toString() {
        return "DepositChargeConfirmRequest[chargeNumber="
                + chargeNumber
                + ", amount="
                + amount
                + "]";
    }
}
