package com.zari.payment.domain;

import com.zari.common.entity.BaseCreatedEntity;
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

/** 예치금 거래 내역. 잔액이 바뀔 때마다 한 줄씩 추가하고, 추가한 뒤에는 고치거나 지우지 않는다. */
@Getter
@Entity
@Table(name = "wallet_transactions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WalletTransaction extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long walletId;

    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String transactionNumber;

    /** 같은 일이 두 번 기록되는 것을 DB에서 막는 키. */
    @Column(nullable = false, unique = true, updatable = false, length = 120)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private TransactionType type;

    /** 바뀐 금액. 들어오면 양수, 나가면 음수다. */
    @Column(nullable = false, updatable = false)
    private long amount;

    @Column(nullable = false, updatable = false)
    private long balanceAfter;

    @Column(updatable = false)
    private Long chargeId;

    private WalletTransaction(
            Long walletId,
            TransactionType type,
            String idempotencyKey,
            long amount,
            long balanceAfter,
            Long chargeId) {
        this.walletId = walletId;
        this.transactionNumber = generateTransactionNumber();
        this.type = type;
        this.idempotencyKey = idempotencyKey;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.chargeId = chargeId;
    }

    /** 충전 거래. 잔액을 늘린 뒤의 지갑을 넘겨야 거래 후 잔액이 맞는다. */
    public static WalletTransaction charge(Wallet wallet, DepositCharge charge) {
        return new WalletTransaction(
                wallet.getId(),
                TransactionType.CHARGE,
                chargeKey(charge.getId()),
                charge.getAmount(),
                wallet.getBalance(),
                charge.getId());
    }

    public static String chargeKey(Long chargeId) {
        return "CHARGE:" + chargeId;
    }

    private static String generateTransactionNumber() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return "TXN-" + date + "-" + random.toUpperCase(Locale.ROOT);
    }
}
