package com.zari.payment.infrastructure;

import com.zari.payment.domain.DepositCharge;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface DepositChargeJpaRepository extends JpaRepository<DepositCharge, Long> {

    Optional<DepositCharge> findByIdAndWalletId(Long id, Long walletId);

    @Query(
            """
            SELECT COALESCE(SUM(c.amount), 0)
            FROM DepositCharge c
            WHERE c.walletId = :walletId
              AND c.id <> :excludedChargeId
              AND c.status = com.zari.payment.domain.ChargeStatus.REQUESTED
              AND c.confirmStartedAt > :startedAfter
            """)
    long sumConfirmingAmount(
            @Param("walletId") Long walletId,
            @Param("excludedChargeId") Long excludedChargeId,
            @Param("startedAfter") LocalDateTime startedAfter);
}
