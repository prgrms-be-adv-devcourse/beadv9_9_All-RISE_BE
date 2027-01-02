package com.zari.payment.domain;

import java.time.LocalDateTime;
import java.util.Optional;

public interface DepositChargeRepository {

    DepositCharge save(DepositCharge charge);

    Optional<DepositCharge> findByIdAndWalletId(Long id, Long walletId);

    /** 이 충전 건을 뺀, 같은 지갑에서 승인 중인 충전 금액의 합. startedAfter보다 전에 시작한 건은 세지 않는다. */
    long sumConfirmingAmount(Long walletId, Long excludedChargeId, LocalDateTime startedAfter);
}
