package com.zari.payment.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.zari.TestcontainersConfiguration;
import com.zari.payment.domain.Wallet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// 동시 요청은 스레드마다 커밋돼야 확인할 수 있어서 @Transactional 대신 직접 지운다
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class WalletServiceTest {

    private static final Long USER_ID = 1L;

    @Autowired private WalletService walletService;
    @Autowired private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM wallets");
    }

    @Test
    @DisplayName("지갑이 없으면 잔액 0인 지갑을 만들어 돌려준다")
    void createWhenAbsent() {
        // when
        WalletBalanceInfo result = walletService.getBalance(USER_ID);

        // then
        assertThat(result.walletId()).isNotNull();
        assertThat(result.balance()).isZero();
        assertThat(result.balanceLimit()).isEqualTo(1_000_000L);
        assertThat(result.chargeableAmount()).isEqualTo(1_000_000L);
        assertThat(countWallets(USER_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("지갑이 있으면 새로 만들지 않고 저장된 잔액을 돌려준다")
    void returnExisting() {
        // given
        Long walletId = walletService.getBalance(USER_ID).walletId();
        updateBalance(USER_ID, 120_000L);

        // when
        WalletBalanceInfo result = walletService.getBalance(USER_ID);

        // then
        assertThat(result)
                .isEqualTo(new WalletBalanceInfo(walletId, 120_000L, 1_000_000L, 880_000L));
        assertThat(countWallets(USER_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("다른 회원의 잔액이 섞이지 않는다")
    void separateByUser() {
        // given
        Long otherUserId = 2L;
        walletService.getBalance(otherUserId);
        updateBalance(otherUserId, 50_000L);

        // when
        WalletBalanceInfo result = walletService.getBalance(USER_ID);

        // then
        assertThat(result.balance()).isZero();
        assertThat(walletService.getBalance(otherUserId).balance()).isEqualTo(50_000L);
    }

    @Test
    @DisplayName("지갑을 만들면 생성 시각과 수정 시각이 들어간다")
    void fillTimes() {
        // when
        Wallet wallet = walletService.createIfAbsent(USER_ID);

        // then
        assertThat(wallet.getCreatedAt()).isNotNull();
        assertThat(wallet.getUpdatedAt()).isEqualTo(wallet.getCreatedAt());
    }

    @Test
    @DisplayName("같은 회원이 처음 조회를 동시에 10번 해도 모두 성공하고 지갑은 하나만 생긴다")
    void createOnceWhenConcurrent() throws Exception {
        // given
        int requestCount = 10;
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<WalletBalanceInfo>> futures = new ArrayList<>();

        // when
        try (ExecutorService executor = Executors.newFixedThreadPool(requestCount)) {
            for (int i = 0; i < requestCount; i++) {
                futures.add(
                        executor.submit(() -> {
                            ready.countDown();
                            start.await();
                            return walletService.getBalance(USER_ID);
                        }));
            }
            ready.await();
            start.countDown();
        }

        // then
        List<Long> walletIds = new ArrayList<>();
        for (Future<WalletBalanceInfo> future : futures) {
            walletIds.add(future.get(10, TimeUnit.SECONDS).walletId());
        }
        assertThat(walletIds).hasSize(requestCount).containsOnly(walletIds.getFirst());
        assertThat(countWallets(USER_ID)).isEqualTo(1);
    }

    private void updateBalance(Long userId, long balance) {
        jdbcTemplate.update("UPDATE wallets SET balance = ? WHERE user_id = ?", balance, userId);
    }

    private int countWallets(Long userId) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM wallets WHERE user_id = ?", Integer.class, userId);
    }
}
