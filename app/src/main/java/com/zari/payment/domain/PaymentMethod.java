package com.zari.payment.domain;

/** 충전 수단. 나중에 예치금을 계좌로 환급하면 카드 현금화에 쓰일 수 있어 계좌이체만 받는다. */
public enum PaymentMethod {
    TRANSFER
}
