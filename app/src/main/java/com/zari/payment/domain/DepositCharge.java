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
import java.time.LocalDate;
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
