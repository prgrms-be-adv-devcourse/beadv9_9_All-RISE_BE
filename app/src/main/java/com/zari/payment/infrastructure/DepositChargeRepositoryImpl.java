package com.zari.payment.infrastructure;

import com.zari.payment.domain.DepositCharge;
import com.zari.payment.domain.DepositChargeRepository;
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
}
