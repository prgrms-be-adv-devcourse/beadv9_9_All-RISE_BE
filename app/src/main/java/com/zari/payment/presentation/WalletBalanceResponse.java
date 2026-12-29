package com.zari.payment.presentation;

import com.zari.payment.application.WalletBalanceInfo;

/** 예치금 잔액 조회 응답. 금액 단위는 원이다. */
public record WalletBalanceResponse(
        Long walletId, long balance, long balanceLimit, long chargeableAmount) {

    static WalletBalanceResponse from(WalletBalanceInfo info) {
        return new WalletBalanceResponse(
                info.walletId(), info.balance(), info.balanceLimit(), info.chargeableAmount());
    }
}
