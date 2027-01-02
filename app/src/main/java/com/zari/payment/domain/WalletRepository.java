package com.zari.payment.domain;

import java.util.Optional;

public interface WalletRepository {

    Optional<Wallet> findByUserId(Long userId);

    /** 지갑을 잠그고 읽는다. 트랜잭션이 끝날 때까지 다른 요청은 같은 지갑을 바꾸지 못하고 기다린다. */
    Optional<Wallet> findByUserIdForUpdate(Long userId);

    /** 잔액 0인 지갑을 만든다. 이미 있으면 아무것도 하지 않는다. */
    void insertIfAbsent(Long userId);
}
