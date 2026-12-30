package com.zari.payment.application;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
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
        validateBalanceLimit(wallet, amount);
        return DepositChargeInfo.from(
                depositChargeRepository.save(charge), customerKeyGenerator.generate(userId));
    }

    // 결제창을 열기 전에 미리 알려 주는 확인이다. 요청 여러 건이 함께 통과할 수 있어서 승인할 때 다시 확인해야 한다
    private void validateBalanceLimit(Wallet wallet, long amount) {
        if (amount > wallet.chargeableAmount()) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_STATE, "예치금은 1,000,000원까지 보유할 수 있습니다. 충전 금액을 줄여 주십시오.");
        }
    }
}
