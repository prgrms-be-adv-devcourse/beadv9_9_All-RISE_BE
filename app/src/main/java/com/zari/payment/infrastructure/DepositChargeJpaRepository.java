package com.zari.payment.infrastructure;

import com.zari.payment.domain.DepositCharge;
import org.springframework.data.jpa.repository.JpaRepository;

interface DepositChargeJpaRepository extends JpaRepository<DepositCharge, Long> {}
