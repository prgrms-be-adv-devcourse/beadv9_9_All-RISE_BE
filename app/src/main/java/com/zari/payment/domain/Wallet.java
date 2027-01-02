package com.zari.payment.domain;

import com.zari.common.entity.BaseTimeEntity;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 예치금 지갑. 회원 한 명당 하나만 있다. */
@Getter
@Entity
@Table(name = "wallets")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Wallet extends BaseTimeEntity {

    /** 보유 한도(원). 충전 후 잔액이 이 금액을 넘을 수 없다. */
    public static final long BALANCE_LIMIT = 1_000_000L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 회원은 다른 도메인이라 연관관계 대신 ID만 저장한다
    @Column(nullable = false, unique = true, updatable = false)
    private Long userId;

    @Column(nullable = false)
    private long balance;

    /** 더 충전할 수 있는 금액. 환불은 한도와 상관없이 들어와 잔액이 한도를 넘을 수 있으므로 음수 대신 0을 준다. */
    public long chargeableAmount() {
        return Math.max(0, BALANCE_LIMIT - balance);
    }

    /** 잔액을 늘린다. 동시에 충전하면 한쪽이 사라질 수 있으므로 잠근 지갑에서만 부른다. */
    public void charge(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("충전 금액은 0보다 커야 합니다.");
        }
        this.balance += amount;
    }

    /** 충전하면 보유 한도를 넘는지 확인한다. 요청 여러 건이 함께 통과할 수 있어서 요청할 때와 승인할 때 모두 확인한다. */
    public void validateChargeable(long amount) {
        if (amount > chargeableAmount()) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_STATE, "예치금은 1,000,000원까지 보유할 수 있습니다. 충전 금액을 줄여 주십시오.");
        }
    }
}
