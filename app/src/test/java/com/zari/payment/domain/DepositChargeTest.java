package com.zari.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

class DepositChargeTest {

    private static final Long WALLET_ID = 10L;
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 2, 12, 0);

    @ParameterizedTest(name = "{0}원")
    @ValueSource(longs = {10_000, 11_000, 25_000, 31_000, 50_000, 51_000, 100_000, 300_000})
    @DisplayName("10,000원 이상 300,000원 이하이고 1,000원 단위면 계좌이체 충전 요청이 만들어진다")
    void request(long amount) {
        // when
        DepositCharge charge = DepositCharge.request(WALLET_ID, amount);

        // then
        assertThat(charge.getWalletId()).isEqualTo(WALLET_ID);
        assertThat(charge.getAmount()).isEqualTo(amount);
        assertThat(charge.getPaymentMethod()).isEqualTo(PaymentMethod.TRANSFER);
        assertThat(charge.getStatus()).isEqualTo(ChargeStatus.REQUESTED);
    }

    @ParameterizedTest(name = "{0}원")
    @ValueSource(longs = {-10_000, 0, 1_000, 9_000, 9_999})
    @DisplayName("10,000원 미만이면 최소 금액을 안내하며 실패한다")
    void belowMinimum(long amount) {
        assertThatThrownBy(() -> DepositCharge.request(WALLET_ID, amount))
                .isInstanceOf(BusinessException.class)
                .hasMessage("최소 충전 금액은 10,000원입니다.")
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_PARAMETER);
    }

    @ParameterizedTest(name = "{0}원")
    @ValueSource(longs = {300_001, 301_000, 1_000_000})
    @DisplayName("300,000원을 넘으면 1회 최대 금액을 안내하며 실패한다")
    void aboveMaximum(long amount) {
        assertThatThrownBy(() -> DepositCharge.request(WALLET_ID, amount))
                .isInstanceOf(BusinessException.class)
                .hasMessage("1회 최대 충전 금액은 300,000원입니다.")
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_PARAMETER);
    }

    @ParameterizedTest(name = "{0}원")
    @ValueSource(longs = {10_001, 10_010, 10_500, 25_500, 299_999})
    @DisplayName("1,000원 단위가 아니면 단위를 안내하며 실패한다")
    void invalidUnit(long amount) {
        assertThatThrownBy(() -> DepositCharge.request(WALLET_ID, amount))
                .isInstanceOf(BusinessException.class)
                .hasMessage("충전 금액은 1,000원 단위로 입력해 주십시오.")
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_PARAMETER);
    }

    @Test
    @DisplayName("충전 번호는 정해진 형식이고 요청마다 다르다")
    void chargeNumber() {
        // when
        String first = DepositCharge.request(WALLET_ID, 10_000).getChargeNumber();
        String second = DepositCharge.request(WALLET_ID, 10_000).getChargeNumber();

        // then
        assertThat(first).matches("CHG-\\d{8}-[0-9A-F]{8}");
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    @DisplayName("승인하면 APPROVED가 되고 암호화한 결제 키와 승인 시각이 남는다")
    void approve() {
        // given
        DepositCharge charge = DepositCharge.request(WALLET_ID, 50_000L);
        charge.startConfirm(NOW);

        // when
        charge.approve("encrypted-key", NOW);

        // then
        assertThat(charge.getStatus()).isEqualTo(ChargeStatus.APPROVED);
        assertThat(charge.getPgPaymentKeyEnc()).isEqualTo("encrypted-key");
        assertThat(charge.getApprovedAt()).isEqualTo(NOW);
    }

    @ParameterizedTest
    @EnumSource(value = ChargeStatus.class, names = "REQUESTED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("REQUESTED가 아닌 충전은 승인을 시작하거나 승인할 수 없다")
    void confirmInvalidStatus(ChargeStatus status) {
        // given
        DepositCharge charge = DepositCharge.request(WALLET_ID, 50_000L);
        ReflectionTestUtils.setField(charge, "status", status);

        // when & then
        assertThatThrownBy(() -> charge.startConfirm(NOW))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_STATE);
        assertThatThrownBy(() -> charge.approve("encrypted-key", NOW))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_STATE);
    }

    @Test
    @DisplayName("승인 중 표시를 지우면 승인을 시작하지 않은 상태로 돌아간다")
    void releaseConfirm() {
        // given
        DepositCharge charge = DepositCharge.request(WALLET_ID, 50_000L);
        charge.startConfirm(NOW);

        // when
        charge.releaseConfirm();

        // then
        assertThat(charge.isConfirmStarted()).isFalse();
        assertThat(charge.getStatus()).isEqualTo(ChargeStatus.REQUESTED);
    }
}
