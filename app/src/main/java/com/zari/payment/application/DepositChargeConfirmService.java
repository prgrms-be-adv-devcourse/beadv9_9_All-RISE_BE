package com.zari.payment.application;

import com.zari.common.crypto.CryptoService;
import com.zari.common.crypto.KeyPurpose;
import com.zari.common.exception.BusinessException;
import com.zari.payment.application.PaymentGateway.ConfirmResult;
import com.zari.payment.domain.WalletErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 충전 승인의 전체 순서를 맡는다.
 *
 * <p>토스 응답을 기다리는 동안 지갑 잠금과 DB 연결을 붙잡지 않으려고 이 클래스에는 트랜잭션을 걸지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DepositChargeConfirmService {

    private final DepositChargeConfirmProcessor processor;
    private final PaymentGateway paymentGateway;
    private final CryptoService cryptoService;

    public DepositChargeConfirmInfo confirm(
            Long userId, Long chargeId, String paymentKey, String chargeNumber, long amount) {
        // 돈이 나간 뒤에 암호화가 실패하지 않도록 토스를 부르기 전에 해 둔다
        String paymentKeyEnc = cryptoService.encrypt(KeyPurpose.PAYMENT, paymentKey);

        DepositChargeConfirmProcessor.Start start =
                processor.start(userId, chargeId, chargeNumber, amount);
        if (start.approved() != null) {
            return start.approved();
        }

        ConfirmResult result = paymentGateway.confirm(paymentKey, chargeNumber, amount);
        return switch (result) {
            case APPROVED -> approve(userId, chargeId, paymentKeyEnc);
            case REJECTED -> {
                // 결과를 모르는 앞선 요청이 있으면 그 요청이 잡은 자리는 비우지 않는다
                if (start.firstAttempt()) {
                    processor.release(userId, chargeId);
                }
                throw new BusinessException(WalletErrorCode.CHARGE_REJECTED);
            }
            // 돈이 나갔을 수 있으므로 잡아 둔 자리를 비우지 않는다
            case UNKNOWN -> throw new BusinessException(WalletErrorCode.CHARGE_RESULT_UNKNOWN);
        };
    }

    private DepositChargeConfirmInfo approve(Long userId, Long chargeId, String paymentKeyEnc) {
        try {
            return processor.approve(userId, chargeId, paymentKeyEnc);
        } catch (RuntimeException e) {
            // 돈은 나갔는데 잔액에는 없는 상태다. 다시 승인 요청하면 이어서 반영된다
            log.error("토스 승인은 끝났지만 예치금에 반영하지 못했습니다. chargeId={}", chargeId, e);
            throw new BusinessException(WalletErrorCode.CHARGE_RESULT_UNKNOWN);
        }
    }
}
