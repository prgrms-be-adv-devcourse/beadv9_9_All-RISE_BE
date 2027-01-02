package com.zari.payment.application;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.payment.domain.ChargeStatus;
import com.zari.payment.domain.DepositCharge;
import com.zari.payment.domain.DepositChargeRepository;
import com.zari.payment.domain.Wallet;
import com.zari.payment.domain.WalletRepository;
import com.zari.payment.domain.WalletTransaction;
import com.zari.payment.domain.WalletTransactionRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 충전 승인 중 DB를 바꾸는 단계들. 메서드 하나가 트랜잭션 하나다.
 *
 * <p>모두 지갑을 먼저 잠그고 나서 충전 건을 읽는다. 순서가 바뀌면 다른 요청이 고치기 전의 값을 보고 판단할 수 있다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class DepositChargeConfirmProcessor {

    private final WalletRepository walletRepository;
    private final DepositChargeRepository depositChargeRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final Clock clock;

    /** 승인해도 되는지 확인하고 한도 자리를 잡는다. 이미 승인된 건이면 그때의 결과를 돌려준다. */
    @Transactional
    public Start start(Long userId, Long chargeId, String chargeNumber, long amount) {
        Wallet wallet = lockWallet(userId);
        DepositCharge charge = findCharge(chargeId, wallet);
        charge.validateMatches(chargeNumber, amount);
        if (charge.getStatus() == ChargeStatus.APPROVED) {
            return new Start(false, approvedResult(charge));
        }

        LocalDateTime now = LocalDateTime.now(clock);
        boolean firstAttempt = !charge.isConfirmStarted();
        charge.startConfirm(now);
        // 다시 시도하는 건은 돈이 이미 나갔을 수도 있어서, 그 사이 한도가 찼더라도 막지 않는다
        if (firstAttempt) {
            validateLimit(wallet, charge, now);
        }
        return new Start(firstAttempt, null);
    }

    // 승인 중인 다른 충전은 아직 잔액에 없어서 더해서 확인한다
    private void validateLimit(Wallet wallet, DepositCharge charge, LocalDateTime now) {
        long confirming =
                depositChargeRepository.sumConfirmingAmount(
                        wallet.getId(), charge.getId(), now.minus(DepositCharge.CONFIRM_HOLD_TIME));
        wallet.validateChargeable(confirming + charge.getAmount());
    }

    /** 토스가 승인한 충전을 잔액에 반영한다. 상태, 잔액, 거래 내역이 함께 저장되거나 함께 취소된다. */
    @Transactional
    public DepositChargeConfirmInfo approve(Long userId, Long chargeId, String pgPaymentKeyEnc) {
        Wallet wallet = lockWallet(userId);
        DepositCharge charge = findCharge(chargeId, wallet);
        // 같은 충전 건을 동시에 두 번 요청하면 먼저 끝난 쪽이 이미 반영했다
        if (charge.getStatus() == ChargeStatus.APPROVED) {
            return approvedResult(charge);
        }

        charge.approve(pgPaymentKeyEnc, LocalDateTime.now(clock));
        wallet.charge(charge.getAmount());
        if (wallet.getBalance() > Wallet.BALANCE_LIMIT) {
            // 이미 돈을 받았으므로 한도를 넘어도 반영한다
            log.warn("보유 한도를 넘겨 충전했습니다. chargeId={}", chargeId);
        }
        WalletTransaction transaction =
                walletTransactionRepository.save(WalletTransaction.charge(wallet, charge));
        return DepositChargeConfirmInfo.of(charge, transaction);
    }

    /** 토스가 거절한 충전이 잡아 둔 한도 자리를 비운다. */
    @Transactional
    public void release(Long userId, Long chargeId) {
        findCharge(chargeId, lockWallet(userId)).releaseConfirm();
    }

    private Wallet lockWallet(Long userId) {
        return walletRepository.findByUserIdForUpdate(userId).orElseThrow(this::chargeNotFound);
    }

    // 다른 회원의 충전 건도 없는 것과 똑같이 응답해, 그 번호가 있는지 알 수 없게 한다
    private DepositCharge findCharge(Long chargeId, Wallet wallet) {
        return depositChargeRepository
                .findByIdAndWalletId(chargeId, wallet.getId())
                .orElseThrow(this::chargeNotFound);
    }

    private BusinessException chargeNotFound() {
        return new BusinessException(CommonErrorCode.DATA_NOT_FOUND, "충전 내역을 찾을 수 없습니다.");
    }

    private DepositChargeConfirmInfo approvedResult(DepositCharge charge) {
        return walletTransactionRepository
                .findByIdempotencyKey(WalletTransaction.chargeKey(charge.getId()))
                .map(transaction -> DepositChargeConfirmInfo.of(charge, transaction))
                .orElseThrow(() ->
                        new IllegalStateException(
                                "승인된 충전의 거래 내역이 없습니다. chargeId=" + charge.getId()));
    }

    /**
     * 승인 시작 결과.
     *
     * @param firstAttempt 이 요청이 처음 자리를 잡았는지. 결과를 모르는 앞선 시도가 있으면 false
     * @param approved 이미 승인된 건이면 그 결과, 아니면 null
     */
    record Start(boolean firstAttempt, DepositChargeConfirmInfo approved) {}
}
