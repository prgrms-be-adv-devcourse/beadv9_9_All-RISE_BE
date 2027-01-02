package com.zari.payment.domain;

import java.util.Optional;

public interface WalletTransactionRepository {

    WalletTransaction save(WalletTransaction transaction);

    Optional<WalletTransaction> findByIdempotencyKey(String idempotencyKey);
}
