package com.zari.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

class WalletTest {

    @ParameterizedTest(name = "잔액 {0}원 -> 충전 가능 {1}원")
    @CsvSource({"0, 1000000", "120000, 880000", "999999, 1", "1000000, 0", "1050000, 0"})
    @DisplayName("충전 가능 금액은 한도에서 잔액을 뺀 값이고, 한도를 넘으면 0이다")
    void chargeableAmount(long balance, long expected) {
        // given
        Wallet wallet = walletWithBalance(balance);

        // when
        long result = wallet.chargeableAmount();

        // then
        assertThat(result).isEqualTo(expected);
    }

    @ParameterizedTest(name = "잔액 {0}원, 충전 {1}원")
    @CsvSource({"0, 1000000", "700000, 300000", "990000, 10000"})
    @DisplayName("충전 후 잔액이 1,000,000원 이하면 충전할 수 있다")
    void withinBalanceLimit(long balance, long amount) {
        // given
        Wallet wallet = walletWithBalance(balance);

        // when & then
        assertThatCode(() -> wallet.validateChargeable(amount)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "잔액 {0}원, 충전 {1}원")
    @CsvSource({"0, 1000001", "700001, 300000", "1000000, 10000", "1050000, 10000"})
    @DisplayName("충전 후 잔액이 1,000,000원을 넘으면 보유 한도를 안내하며 실패한다")
    void overBalanceLimit(long balance, long amount) {
        // given
        Wallet wallet = walletWithBalance(balance);

        // when & then
        assertThatThrownBy(() -> wallet.validateChargeable(amount))
                .isInstanceOf(BusinessException.class)
                .hasMessage("예치금은 1,000,000원까지 보유할 수 있습니다. 충전 금액을 줄여 주십시오.")
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_STATE);
    }

    @Test
    @DisplayName("충전하면 잔액이 그만큼 늘어난다")
    void charge() {
        // given
        Wallet wallet = walletWithBalance(120_000L);

        // when
        wallet.charge(50_000L);

        // then
        assertThat(wallet.getBalance()).isEqualTo(170_000L);
    }

    @ParameterizedTest(name = "{0}원")
    @ValueSource(longs = {0, -10_000})
    @DisplayName("0원 이하로는 잔액을 늘릴 수 없다")
    void chargeNotPositive(long amount) {
        // given
        Wallet wallet = walletWithBalance(120_000L);

        // when & then
        assertThatThrownBy(() -> wallet.charge(amount))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(wallet.getBalance()).isEqualTo(120_000L);
    }

    private Wallet walletWithBalance(long balance) {
        Wallet wallet = new Wallet();
        ReflectionTestUtils.setField(wallet, "balance", balance);
        return wallet;
    }
}
