package com.zari.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.zari.TestcontainersConfiguration;
import com.zari.common.crypto.CryptoService;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.common.exception.ErrorCode;
import com.zari.payment.application.PaymentGateway.ConfirmResult;
import com.zari.payment.domain.ChargeStatus;
import com.zari.payment.domain.PaymentMethod;
import com.zari.payment.domain.WalletErrorCode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// 커밋과 롤백, 동시 요청까지 확인하려고 @Transactional 대신 직접 지운다
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DepositChargeConfirmServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final String PAYMENT_KEY = "test-payment-key";

    @Autowired private DepositChargeConfirmService confirmService;
    @Autowired private DepositChargeService chargeService;
    @Autowired private WalletService walletService;
    @Autowired private CryptoService cryptoService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockitoBean private PaymentGateway paymentGateway;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM wallet_transactions");
        jdbcTemplate.update("DELETE FROM deposit_charges");
        jdbcTemplate.update("DELETE FROM wallets");
    }

    @Test
    @DisplayName("승인되면 상태, 잔액, 거래 내역이 함께 반영되고 결제 키는 암호문으로 저장된다")
    void confirm() {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);
        givenBalance(120_000L);
        givenToss(ConfirmResult.APPROVED);

        // when
        DepositChargeConfirmInfo result = confirm(charge);

        // then
        assertThat(result)
                .isEqualTo(
                        new DepositChargeConfirmInfo(
                                charge.chargeId(),
                                charge.chargeNumber(),
                                ChargeStatus.APPROVED,
                                PaymentMethod.TRANSFER,
                                50_000L,
                                170_000L));
        assertThat(balance()).isEqualTo(170_000L);

        Map<String, Object> saved = findCharge(charge);
        assertThat(saved).containsEntry("status", "APPROVED");
        assertThat(saved.get("approved_at")).isNotNull();
        String paymentKeyEnc = (String) saved.get("pg_payment_key_enc");
        assertThat(paymentKeyEnc).doesNotContain(PAYMENT_KEY);
        assertThat(cryptoService.decrypt(paymentKeyEnc)).isEqualTo(PAYMENT_KEY);

        assertThat(jdbcTemplate.queryForList("SELECT * FROM wallet_transactions"))
                .singleElement()
                .satisfies(transaction ->
                        assertThat(transaction)
                                .containsEntry("type", "CHARGE")
                                .containsEntry("amount", 50_000L)
                                .containsEntry("balance_after", 170_000L)
                                .containsEntry("charge_id", charge.chargeId())
                                .containsEntry("idempotency_key", "CHARGE:" + charge.chargeId()));
    }

    @Test
    @DisplayName("토스를 부르는 동안에는 트랜잭션이 열려 있지 않다")
    void callTossOutsideTransaction() {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);
        boolean[] inTransaction = {true};
        given(paymentGateway.confirm(any(), any(), anyLong()))
                .willAnswer(invocation -> {
                    inTransaction[0] =
                            TransactionSynchronizationManager.isActualTransactionActive();
                    return ConfirmResult.APPROVED;
                });

        // when
        confirm(charge);

        // then
        assertThat(inTransaction[0]).isFalse();
    }

    @Test
    @DisplayName("충전 번호나 금액이 충전 요청과 다르면 실패하고 토스를 부르지 않는다")
    void mismatch() {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);

        // when & then
        assertError(
                () ->
                        confirmService.confirm(
                                USER_ID,
                                charge.chargeId(),
                                PAYMENT_KEY,
                                charge.chargeNumber(),
                                10_000L),
                CommonErrorCode.INVALID_PARAMETER);
        assertError(
                () ->
                        confirmService.confirm(
                                USER_ID, charge.chargeId(), PAYMENT_KEY, "CHG-OTHER", 50_000L),
                CommonErrorCode.INVALID_PARAMETER);
        verifyTossCalls(0);
    }

    @Test
    @DisplayName("다른 회원의 충전 건이면 없는 것으로 응답하고 토스를 부르지 않는다")
    void otherUsersCharge() {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);
        walletService.getBalance(OTHER_USER_ID);

        // when & then
        assertError(
                () ->
                        confirmService.confirm(
                                OTHER_USER_ID,
                                charge.chargeId(),
                                PAYMENT_KEY,
                                charge.chargeNumber(),
                                charge.amount()),
                CommonErrorCode.DATA_NOT_FOUND);
        verifyTossCalls(0);
    }

    @ParameterizedTest
    @EnumSource(
            value = ChargeStatus.class,
            names = {"FAILED", "CANCELED"})
    @DisplayName("실패하거나 취소된 충전은 승인하지 않는다")
    void invalidStatus(ChargeStatus status) {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);
        jdbcTemplate.update(
                "UPDATE deposit_charges SET status = ? WHERE id = ?",
                status.name(),
                charge.chargeId());

        // when & then
        assertError(() -> confirm(charge), CommonErrorCode.INVALID_STATE);
        verifyTossCalls(0);
    }

    @Test
    @DisplayName("이미 승인된 충전을 다시 요청하면 토스를 부르지 않고 처음 결과를 돌려준다")
    void confirmAgain() {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);
        givenToss(ConfirmResult.APPROVED);
        DepositChargeConfirmInfo first = confirm(charge);

        // when
        DepositChargeConfirmInfo second = confirm(charge);

        // then
        assertThat(second).isEqualTo(first);
        assertThat(balance()).isEqualTo(50_000L);
        verifyTossCalls(1);
    }

    @Test
    @DisplayName("토스가 거절하면 잔액은 그대로고, 잡아 둔 한도 자리가 바로 비워진다")
    void rejected() {
        // given
        DepositChargeInfo rejected = givenCharge(200_000L);
        DepositChargeInfo other = givenCharge(200_000L);
        givenBalance(800_000L);
        givenToss(ConfirmResult.REJECTED);

        // when & then
        assertError(() -> confirm(rejected), WalletErrorCode.CHARGE_REJECTED);
        assertThat(balance()).isEqualTo(800_000L);
        assertThat(countTransactions()).isZero();

        givenToss(ConfirmResult.APPROVED);
        assertThat(confirm(other).balance()).isEqualTo(1_000_000L);
    }

    @Test
    @DisplayName("결과를 알 수 없으면 10분 동안 한도 자리를 남겨 두고, 그 뒤에는 계산에서 뺀다")
    void unknown() {
        // given
        DepositChargeInfo unknown = givenCharge(200_000L);
        DepositChargeInfo other = givenCharge(200_000L);
        givenBalance(800_000L);
        givenToss(ConfirmResult.UNKNOWN);

        // when & then
        assertError(() -> confirm(unknown), WalletErrorCode.CHARGE_RESULT_UNKNOWN);
        assertThat(balance()).isEqualTo(800_000L);

        givenToss(ConfirmResult.APPROVED);
        assertError(() -> confirm(other), CommonErrorCode.INVALID_STATE);

        passHoldTime(unknown);
        assertThat(confirm(other).balance()).isEqualTo(1_000_000L);
    }

    @Test
    @DisplayName("결과를 모르는 시도가 있던 충전은 다시 요청했을 때 거절돼도 자리를 비우지 않는다")
    void rejectedAfterUnknown() {
        // given
        DepositChargeInfo charge = givenCharge(200_000L);
        givenToss(ConfirmResult.UNKNOWN);
        assertError(() -> confirm(charge), WalletErrorCode.CHARGE_RESULT_UNKNOWN);

        // when
        givenToss(ConfirmResult.REJECTED);
        assertError(() -> confirm(charge), WalletErrorCode.CHARGE_REJECTED);

        // then
        assertThat(findCharge(charge).get("confirm_started_at")).isNotNull();
    }

    @Test
    @DisplayName("토스 승인 뒤 저장에 실패하면 모두 롤백되고, 다시 요청하면 이어서 반영된다")
    void saveFailedAfterApproval() {
        // given
        DepositChargeInfo charge = givenCharge(50_000L);
        givenToss(ConfirmResult.APPROVED);
        insertConflictingTransaction(charge);

        // when
        assertError(() -> confirm(charge), WalletErrorCode.CHARGE_RESULT_UNKNOWN);

        // then
        assertThat(balance()).isZero();
        assertThat(findCharge(charge)).containsEntry("status", "REQUESTED");

        jdbcTemplate.update("DELETE FROM wallet_transactions");
        assertThat(confirm(charge).balance()).isEqualTo(50_000L);
    }

    @Test
    @DisplayName("돈이 나갔을 수 있는 충전은 그 사이 한도가 찼어도 다시 요청하면 반영한다")
    void retryAfterLimitFilled() {
        // given
        DepositChargeInfo charge = givenCharge(200_000L);
        givenToss(ConfirmResult.UNKNOWN);
        assertError(() -> confirm(charge), WalletErrorCode.CHARGE_RESULT_UNKNOWN);
        passHoldTime(charge);
        givenBalance(1_000_000L);

        // when
        givenToss(ConfirmResult.APPROVED);
        DepositChargeConfirmInfo result = confirm(charge);

        // then
        assertThat(result.balance()).isEqualTo(1_200_000L);
    }

    @Test
    @DisplayName("한도를 넘는 두 충전을 동시에 승인하면 하나만 성공하고 나머지는 토스를 부르지 않는다")
    void concurrentOverLimit() throws Exception {
        // given
        DepositChargeInfo first = givenCharge(200_000L);
        DepositChargeInfo second = givenCharge(200_000L);
        givenBalance(800_000L);
        givenSlowApproval();

        // when
        List<Object> results = confirmTogether(first, second);

        // then
        assertThat(results)
                .filteredOn(DepositChargeConfirmInfo.class::isInstance)
                .singleElement()
                .extracting("balance")
                .isEqualTo(1_000_000L);
        assertThat(results).filteredOn(CommonErrorCode.INVALID_STATE::equals).hasSize(1);
        assertThat(balance()).isEqualTo(1_000_000L);
        verifyTossCalls(1);
    }

    @Test
    @DisplayName("한도 안의 두 충전을 동시에 승인하면 둘 다 빠짐없이 더해진다")
    void concurrentDifferentCharges() throws Exception {
        // given
        DepositChargeInfo first = givenCharge(200_000L);
        DepositChargeInfo second = givenCharge(100_000L);
        givenSlowApproval();

        // when
        List<Object> results = confirmTogether(first, second);

        // then
        assertThat(results).hasOnlyElementsOfType(DepositChargeConfirmInfo.class);
        assertThat(balance()).isEqualTo(300_000L);
        assertThat(sumTransactions()).isEqualTo(300_000L);
    }

    @Test
    @DisplayName("같은 충전을 동시에 두 번 승인해도 잔액은 한 번만 늘어난다")
    void concurrentSameCharge() throws Exception {
        // given
        DepositChargeInfo charge = givenCharge(200_000L);
        givenSlowApproval();

        // when
        List<Object> results = confirmTogether(charge, charge);

        // then
        assertThat(results).hasOnlyElementsOfType(DepositChargeConfirmInfo.class);
        assertThat(balance()).isEqualTo(200_000L);
        assertThat(countTransactions()).isEqualTo(1);
    }

    private DepositChargeInfo givenCharge(long amount) {
        return chargeService.request(USER_ID, amount);
    }

    private void givenBalance(long balance) {
        jdbcTemplate.update("UPDATE wallets SET balance = ? WHERE user_id = ?", balance, USER_ID);
    }

    private void givenToss(ConfirmResult result) {
        given(paymentGateway.confirm(any(), any(), anyLong())).willReturn(result);
    }

    // 두 요청이 모두 토스 응답을 기다리는 상황이 겹치도록 늦게 응답한다
    private void givenSlowApproval() {
        given(paymentGateway.confirm(any(), any(), anyLong()))
                .willAnswer(invocation -> {
                    Thread.sleep(300);
                    return ConfirmResult.APPROVED;
                });
    }

    private void passHoldTime(DepositChargeInfo charge) {
        jdbcTemplate.update(
                "UPDATE deposit_charges SET confirm_started_at = confirm_started_at"
                        + " - INTERVAL '11 minutes' WHERE id = ?",
                charge.chargeId());
    }

    // 같은 멱등 키를 미리 넣어 거래 내역 저장이 UNIQUE 위반으로 실패하게 한다
    private void insertConflictingTransaction(DepositChargeInfo charge) {
        jdbcTemplate.update(
                "INSERT INTO wallet_transactions (wallet_id, transaction_number, idempotency_key,"
                        + " type, amount, balance_after, created_at)"
                        + " VALUES (0, 'TXN-CONFLICT', ?, 'CHARGE', 1, 1, now())",
                "CHARGE:" + charge.chargeId());
    }

    private DepositChargeConfirmInfo confirm(DepositChargeInfo charge) {
        return confirmService.confirm(
                USER_ID, charge.chargeId(), PAYMENT_KEY, charge.chargeNumber(), charge.amount());
    }

    /** 두 요청을 동시에 보내고, 성공하면 결과를, 실패하면 오류 코드를 모은다. */
    private List<Object> confirmTogether(DepositChargeInfo first, DepositChargeInfo second)
            throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<Object>> futures =
                    Stream.of(first, second)
                            .map(charge ->
                                    executor.submit(() -> {
                                        barrier.await(5, TimeUnit.SECONDS);
                                        return confirmOrErrorCode(charge);
                                    }))
                            .toList();
            return List.of(
                    futures.get(0).get(20, TimeUnit.SECONDS),
                    futures.get(1).get(20, TimeUnit.SECONDS));
        }
    }

    private Object confirmOrErrorCode(DepositChargeInfo charge) {
        try {
            return confirm(charge);
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }

    private void verifyTossCalls(int count) {
        verify(paymentGateway, times(count)).confirm(any(), any(), anyLong());
    }

    private Map<String, Object> findCharge(DepositChargeInfo charge) {
        return jdbcTemplate.queryForMap(
                "SELECT * FROM deposit_charges WHERE id = ?", charge.chargeId());
    }

    private long balance() {
        return walletService.getBalance(USER_ID).balance();
    }

    private int countTransactions() {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM wallet_transactions", Integer.class);
    }

    private long sumTransactions() {
        return jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM wallet_transactions", Long.class);
    }
}
