package com.zari.payment.infrastructure;

import com.zari.payment.domain.Wallet;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface WalletJpaRepository extends JpaRepository<Wallet, Long> {

    Optional<Wallet> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.userId = :userId")
    Optional<Wallet> findByUserIdForUpdate(@Param("userId") Long userId);

    // save()로 저장하면 동시 요청 때 중복 오류가 나고, PostgreSQL은 오류가 난 트랜잭션을 더 쓸 수 없다.
    // 그래서 중복이면 오류 없이 넘어가는 SQL을 직접 쓴다
    @Modifying
    @Query(
            value =
                    """
                    INSERT INTO wallets (user_id, balance, created_at, updated_at)
                    VALUES (:userId, 0, :now, :now)
                    ON CONFLICT (user_id) DO NOTHING
                    """,
            nativeQuery = true)
    void insertIfAbsent(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
