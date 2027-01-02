package com.zari.payment.infrastructure;

import com.zari.payment.domain.WalletTransaction;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface WalletTransactionJpaRepository extends JpaRepository<WalletTransaction, Long> {

    Optional<WalletTransaction> findByIdempotencyKey(String idempotencyKey);
}
