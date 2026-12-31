package com.zari.payment.presentation;

import jakarta.validation.constraints.NotNull;

/** 충전 요청. 금액 범위와 단위는 DepositCharge가 확인한다. */
public record DepositChargeRequest(@NotNull(message = "충전 금액을 입력해 주십시오.") Long amount) {}
