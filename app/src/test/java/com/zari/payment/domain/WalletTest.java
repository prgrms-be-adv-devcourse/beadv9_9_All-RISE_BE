package com.zari.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

class WalletTest {

    @ParameterizedTest(name = "잔액 {0}원 -> 충전 가능 {1}원")
    @CsvSource({"0, 1000000", "120000, 880000", "999999, 1", "1000000, 0", "1050000, 0"})
    @DisplayName("충전 가능 금액은 한도에서 잔액을 뺀 값이고, 한도를 넘으면 0이다")
    void chargeableAmount(long balance, long expected) {
        // given
        Wallet wallet = new Wallet();
        ReflectionTestUtils.setField(wallet, "balance", balance);

        // when
        long result = wallet.chargeableAmount();

        // then
        assertThat(result).isEqualTo(expected);
    }
}
