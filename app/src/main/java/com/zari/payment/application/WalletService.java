package com.zari.payment.application;

import com.zari.payment.domain.Wallet;
import com.zari.payment.domain.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    // 지갑이 없으면 만들기 때문에 조회지만 readOnly로 두지 않는다
    @Transactional
    public WalletBalanceInfo getBalance(Long userId) {
        return WalletBalanceInfo.from(createIfAbsent(userId));
    }

    /** 회원의 지갑을 돌려준다. 없으면 잔액 0으로 만든다. 동시에 여러 번 불러도 하나만 생긴다. */
    @Transactional
    public Wallet createIfAbsent(Long userId) {
        return walletRepository.findByUserId(userId).orElseGet(() -> create(userId));
    }

    private Wallet create(Long userId) {
        walletRepository.insertIfAbsent(userId);
        // 다른 요청이 먼저 만들었을 수도 있어서, 누가 만들었든 저장된 지갑을 다시 읽는다
        return walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("지갑을 만들었지만 조회되지 않습니다."));
    }
}
