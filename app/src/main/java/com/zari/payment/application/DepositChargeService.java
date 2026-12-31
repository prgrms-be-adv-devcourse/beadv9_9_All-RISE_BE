package com.zari.payment.application;

import com.zari.payment.domain.DepositCharge;
import com.zari.payment.domain.DepositChargeRepository;
import com.zari.payment.domain.Wallet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DepositChargeService {

    private final WalletService walletService;
    private final DepositChargeRepository depositChargeRepository;
    private final CustomerKeyGenerator customerKeyGenerator;

    /** 충전 건을 REQUESTED로 저장한다. 돈은 토스 승인이 끝난 뒤에 들어온다. */
    @Transactional
    public DepositChargeInfo request(Long userId, long amount) {
        Wallet wallet = walletService.createIfAbsent(userId);
        DepositCharge charge = DepositCharge.request(wallet.getId(), amount);
        wallet.validateChargeable(amount);
        return DepositChargeInfo.from(
                depositChargeRepository.save(charge), customerKeyGenerator.generate(userId));
    }
}
