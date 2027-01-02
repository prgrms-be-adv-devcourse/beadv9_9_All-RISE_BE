package com.zari.payment.infrastructure;

import com.zari.payment.domain.Wallet;
import com.zari.payment.domain.WalletRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class WalletRepositoryImpl implements WalletRepository {

    private final WalletJpaRepository walletJpaRepository;

    @Override
    public Optional<Wallet> findByUserId(Long userId) {
        return walletJpaRepository.findByUserId(userId);
    }

    @Override
    public Optional<Wallet> findByUserIdForUpdate(Long userId) {
        return walletJpaRepository.findByUserIdForUpdate(userId);
    }

    @Override
    public void insertIfAbsent(Long userId) {
        // 직접 쓴 SQL에는 BaseTimeEntity의 시각 자동 입력이 적용되지 않아 여기서 넣는다
        walletJpaRepository.insertIfAbsent(userId, LocalDateTime.now());
    }
}
