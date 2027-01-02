package com.zari.payment.domain;

/** 예치금 거래 유형. 로컬 DB에는 이 목록으로 CHECK 제약이 만들어져 나중에 늘리기 번거로우므로 처음부터 모두 적어 둔다. */
public enum TransactionType {
    CHARGE,
    CHARGE_CANCEL,
    CHARGE_CANCEL_RESTORE,
    PAYMENT,
    REFUND,
    WITHDRAWAL,
    WITHDRAWAL_RESTORE
}
