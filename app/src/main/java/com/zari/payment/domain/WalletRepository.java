package com.zari.payment.domain;

import java.util.Optional;

public interface WalletRepository {

    Optional<Wallet> findByUserId(Long userId);

    /** 잔액 0인 지갑을 만든다. 이미 있으면 아무것도 하지 않는다. */
    void insertIfAbsent(Long userId);
}
