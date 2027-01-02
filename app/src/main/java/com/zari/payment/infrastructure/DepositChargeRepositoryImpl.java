package com.zari.payment.infrastructure;

import com.zari.payment.domain.DepositCharge;
import com.zari.payment.domain.DepositChargeRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class DepositChargeRepositoryImpl implements DepositChargeRepository {

    private final DepositChargeJpaRepository depositChargeJpaRepository;

    @Override
    public DepositCharge save(DepositCharge charge) {
        return depositChargeJpaRepository.save(charge);
    }

    @Override
    public Optional<DepositCharge> findByIdAndWalletId(Long id, Long walletId) {
        return depositChargeJpaRepository.findByIdAndWalletId(id, walletId);
    }

    @Override
    public long sumConfirmingAmount(
            Long walletId, Long excludedChargeId, LocalDateTime startedAfter) {
        return depositChargeJpaRepository.sumConfirmingAmount(
                walletId, excludedChargeId, startedAfter);
    }
}
