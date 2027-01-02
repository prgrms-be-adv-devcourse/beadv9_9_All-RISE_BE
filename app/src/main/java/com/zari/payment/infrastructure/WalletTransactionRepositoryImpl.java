package com.zari.payment.infrastructure;

import com.zari.payment.domain.WalletTransaction;
import com.zari.payment.domain.WalletTransactionRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class WalletTransactionRepositoryImpl implements WalletTransactionRepository {

    private final WalletTransactionJpaRepository walletTransactionJpaRepository;

    @Override
    public WalletTransaction save(WalletTransaction transaction) {
        return walletTransactionJpaRepository.save(transaction);
    }

    @Override
    public Optional<WalletTransaction> findByIdempotencyKey(String idempotencyKey) {
        return walletTransactionJpaRepository.findByIdempotencyKey(idempotencyKey);
    }
}
