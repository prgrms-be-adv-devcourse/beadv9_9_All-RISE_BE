package com.zari.payment.application;

import com.zari.payment.domain.Wallet;

/** 예치금 잔액 조회 결과. 금액 단위는 원이다. */
public record WalletBalanceInfo(
        Long walletId, long balance, long balanceLimit, long chargeableAmount) {

    static WalletBalanceInfo from(Wallet wallet) {
        return new WalletBalanceInfo(
                wallet.getId(),
                wallet.getBalance(),
                Wallet.BALANCE_LIMIT,
                wallet.chargeableAmount());
    }
}
