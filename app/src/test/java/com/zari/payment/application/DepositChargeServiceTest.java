package com.zari.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.TestcontainersConfiguration;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// 실패했을 때 롤백까지 확인하려고 @Transactional 대신 직접 지운다
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DepositChargeServiceTest {

    private static final Long USER_ID = 1L;

    @Autowired private DepositChargeService depositChargeService;
    @Autowired private WalletService walletService;
    @Autowired private CustomerKeyGenerator customerKeyGenerator;
    @Autowired private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM deposit_charges");
        jdbcTemplate.update("DELETE FROM wallets");
    }

    @Test
    @DisplayName("충전을 요청하면 REQUESTED로 저장되고 잔액은 그대로다")
    void request() {
        // given
        Long walletId = givenBalance(120_000L);

        // when
        DepositChargeInfo result = depositChargeService.request(USER_ID, 25_000L);

        // then
        assertThat(result.amount()).isEqualTo(25_000L);
        assertThat(result.customerKey()).isEqualTo(customerKeyGenerator.generate(USER_ID));

        Map<String, Object> saved =
                jdbcTemplate.queryForMap(
                        "SELECT * FROM deposit_charges WHERE id = ?", result.chargeId());
        assertThat(saved)
                .containsEntry("wallet_id", walletId)
                .containsEntry("charge_number", result.chargeNumber())
                .containsEntry("payment_method", "TRANSFER")
                .containsEntry("amount", 25_000L)
                .containsEntry("status", "REQUESTED");
        assertThat(walletService.getBalance(USER_ID).balance()).isEqualTo(120_000L);
    }

    @Test
    @DisplayName("지갑이 없는 회원이 충전을 요청하면 지갑도 만들어진다")
    void createWalletWhenAbsent() {
        // when
        DepositChargeInfo result = depositChargeService.request(USER_ID, 10_000L);

        // then
        Long savedWalletId =
                jdbcTemplate.queryForObject(
                        "SELECT wallet_id FROM deposit_charges WHERE id = ?",
                        Long.class,
                        result.chargeId());
        assertThat(savedWalletId).isEqualTo(walletService.getBalance(USER_ID).walletId());
    }

    @ParameterizedTest(name = "잔액 {0}원, 충전 {1}원")
    @CsvSource({"700000, 300000", "950000, 50000", "990000, 10000"})
    @DisplayName("충전 후 잔액이 딱 1,000,000원이면 요청할 수 있다")
    void upToBalanceLimit(long balance, long amount) {
        // given
        givenBalance(balance);

        // when
        depositChargeService.request(USER_ID, amount);

        // then
        assertThat(countCharges()).isEqualTo(1);
    }

    @ParameterizedTest(name = "잔액 {0}원, 충전 {1}원")
    @CsvSource({"701000, 300000", "991000, 10000", "1000000, 10000", "1050000, 10000"})
    @DisplayName("충전 후 잔액이 1,000,000원을 넘으면 실패하고 충전 건을 남기지 않는다")
    void overBalanceLimit(long balance, long amount) {
        // given
        givenBalance(balance);

        // when & then
        assertThatThrownBy(() -> depositChargeService.request(USER_ID, amount))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_STATE);
        assertThat(countCharges()).isZero();
    }

    @ParameterizedTest(name = "{0}원")
    @ValueSource(longs = {9_000, 301_000})
    @DisplayName("금액이 규칙에 맞지 않으면 충전 건을 남기지 않는다")
    void invalidAmount(long amount) {
        assertThatThrownBy(() -> depositChargeService.request(USER_ID, amount))
                .isInstanceOf(BusinessException.class);
        assertThat(countCharges()).isZero();
    }

    private Long givenBalance(long balance) {
        Long walletId = walletService.getBalance(USER_ID).walletId();
        jdbcTemplate.update("UPDATE wallets SET balance = ? WHERE id = ?", balance, walletId);
        return walletId;
    }

    private int countCharges() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM deposit_charges", Integer.class);
    }
}
