package com.zari.payment.domain;

import com.zari.common.entity.BaseTimeEntity;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 예치금 충전 건. 결제창을 열기 전에 먼저 저장해 두고, 승인할 때 금액이 바뀌지 않았는지 비교한다. */
@Getter
@Entity
@Table(name = "deposit_charges")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DepositCharge extends BaseTimeEntity {

    /** 승인 중 표시가 유효한 시간. 서버가 꺼져 결과를 모르는 건이 한도를 계속 차지하지 않게 한다. */
    public static final Duration CONFIRM_HOLD_TIME = Duration.ofMinutes(10);

    private static final long MIN_AMOUNT = 10_000L;
    // 금액을 잘못 입력해 크게 충전하는 일을 막는다
    private static final long MAX_AMOUNT = 300_000L;
    private static final long AMOUNT_UNIT = 1_000L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long walletId;

    /** 토스 결제창의 orderId로도 쓴다. */
    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String chargeNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Column(nullable = false, updatable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ChargeStatus status;

    /** 승인 처리를 시작한 시각. 보유 한도를 계산할 때 승인 중인 금액을 찾는 데 쓴다. */
    private LocalDateTime confirmStartedAt;

    /** 암호화한 토스 결제 키. 충전을 취소할 때 쓴다. */
    @Column(length = 1024)
    private String pgPaymentKeyEnc;

    private LocalDateTime approvedAt;

    private DepositCharge(Long walletId, long amount) {
        this.walletId = walletId;
        this.chargeNumber = generateChargeNumber();
        this.paymentMethod = PaymentMethod.TRANSFER;
        this.amount = amount;
        this.status = ChargeStatus.REQUESTED;
    }

    /** 충전을 요청한다. 잔액은 아직 바뀌지 않는다. */
    public static DepositCharge request(Long walletId, long amount) {
        validateAmount(amount);
        return new DepositCharge(walletId, amount);
    }

    /** 승인하려는 내용이 처음 요청한 충전과 같은지 확인한다. 화면에서 금액을 바꿔 보내는 것을 막는다. */
    public void validateMatches(String chargeNumber, long amount) {
        if (!this.chargeNumber.equals(chargeNumber) || this.amount != amount) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_PARAMETER, "충전 번호나 금액이 충전 요청과 다릅니다.");
        }
    }

    /** 승인을 시작한 적이 있는지. 거절된 시도는 표시를 지우므로, true면 돈이 이미 나갔을 수도 있다. */
    public boolean isConfirmStarted() {
        return confirmStartedAt != null;
    }

    /** 승인 중으로 표시해 보유 한도에서 자리를 잡는다. */
    public void startConfirm(LocalDateTime now) {
        validateRequested();
        this.confirmStartedAt = now;
    }

    /** 승인 중 표시를 지워 잡아 둔 자리를 비운다. */
    public void releaseConfirm() {
        if (status == ChargeStatus.REQUESTED) {
            this.confirmStartedAt = null;
        }
    }

    public void approve(String pgPaymentKeyEnc, LocalDateTime now) {
        validateRequested();
        this.status = ChargeStatus.APPROVED;
        this.pgPaymentKeyEnc = pgPaymentKeyEnc;
        this.approvedAt = now;
    }

    private void validateRequested() {
        if (status != ChargeStatus.REQUESTED) {
            throw new BusinessException(CommonErrorCode.INVALID_STATE, "승인할 수 없는 충전입니다.");
        }
    }

    private static void validateAmount(long amount) {
        if (amount < MIN_AMOUNT) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER, "최소 충전 금액은 10,000원입니다.");
        }
        if (amount > MAX_AMOUNT) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_PARAMETER, "1회 최대 충전 금액은 300,000원입니다.");
        }
        if (amount % AMOUNT_UNIT != 0) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_PARAMETER, "충전 금액은 1,000원 단위로 입력해 주십시오.");
        }
    }

    // 순서대로 매기면 다른 회원의 충전 번호를 짐작할 수 있어서 뒷자리는 무작위로 만든다
    private static String generateChargeNumber() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String random = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        return "CHG-" + date + "-" + random;
    }
}
