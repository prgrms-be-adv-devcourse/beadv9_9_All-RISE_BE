package com.zari.payment.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.payment.application.DepositChargeConfirmInfo;
import com.zari.payment.application.DepositChargeConfirmService;
import com.zari.payment.application.DepositChargeInfo;
import com.zari.payment.application.DepositChargeService;
import com.zari.payment.domain.ChargeStatus;
import com.zari.payment.domain.PaymentMethod;
import com.zari.payment.domain.WalletErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(DepositChargeController.class)
class DepositChargeControllerTest {

    private static final String CHARGE_NUMBER = "CHG-20261230-7F3A9C21";
    private static final String CONFIRM_BODY =
            """
            {"paymentKey": "pay-key", "chargeNumber": "CHG-20261230-7F3A9C21", "amount": 50000}
            """;

    @Autowired private MockMvc mockMvc;
    @MockitoBean private DepositChargeService depositChargeService;
    @MockitoBean private DepositChargeConfirmService depositChargeConfirmService;

    @Test
    @DisplayName("충전을 요청하면 토스 결제창에 필요한 값을 응답한다")
    void request() throws Exception {
        // given
        given(depositChargeService.request(1L, 25_000L))
                .willReturn(
                        new DepositChargeInfo(
                                31L, "CHG-20261230-7F3A9C21", 25_000L, "customer-key"));

        // when
        ResultActions result = requestCharge("{\"amount\": 25000}");

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.errNo").value(0))
                .andExpect(jsonPath("$.data.chargeId").value(31))
                .andExpect(jsonPath("$.data.chargeNumber").value("CHG-20261230-7F3A9C21"))
                .andExpect(jsonPath("$.data.amount").value(25_000))
                .andExpect(jsonPath("$.data.orderName").value("Zari 예치금 충전"))
                .andExpect(jsonPath("$.data.customerKey").value("customer-key"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"{}", "{\"amount\": null}", "{\"amount\": \"abc\"}"})
    @DisplayName("금액이 없거나 숫자가 아니면 400으로 응답하고 충전을 요청하지 않는다")
    void invalidBody(String body) throws Exception {
        // when
        ResultActions result = requestCharge(body);

        // then
        result.andExpect(status().isBadRequest());
        verifyNoInteractions(depositChargeService);
    }

    @ParameterizedTest
    @EnumSource(
            value = CommonErrorCode.class,
            names = {"INVALID_PARAMETER", "INVALID_STATE"})
    @DisplayName("금액 규칙 위반은 400, 한도 초과는 409로 안내 문구와 함께 응답한다")
    void businessError(CommonErrorCode errorCode) throws Exception {
        // given
        given(depositChargeService.request(1L, 25_000L))
                .willThrow(new BusinessException(errorCode, "안내 문구"));
        int expectedStatus = errorCode == CommonErrorCode.INVALID_PARAMETER ? 400 : 409;

        // when
        ResultActions result = requestCharge("{\"amount\": 25000}");

        // then
        result.andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.errMsg").value("안내 문구"));
    }

    @Test
    @DisplayName("로그인하지 않으면 401로 응답하고 충전을 요청하지 않는다")
    void notLoggedIn() throws Exception {
        // when
        ResultActions result =
                mockMvc.perform(
                        post("/wallet/charges")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\": 25000}"));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errNo").value(501));
        verifyNoInteractions(depositChargeService);
    }

    @Test
    @DisplayName("충전을 승인하면 충전 금액과 처리 후 잔액을 응답한다")
    void confirm() throws Exception {
        // given
        given(depositChargeConfirmService.confirm(1L, 31L, "pay-key", CHARGE_NUMBER, 50_000L))
                .willReturn(
                        new DepositChargeConfirmInfo(
                                31L,
                                CHARGE_NUMBER,
                                ChargeStatus.APPROVED,
                                PaymentMethod.TRANSFER,
                                50_000L,
                                170_000L));

        // when
        ResultActions result = confirmCharge(CONFIRM_BODY);

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.errNo").value(0))
                .andExpect(jsonPath("$.data.chargeId").value(31))
                .andExpect(jsonPath("$.data.chargeNumber").value(CHARGE_NUMBER))
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.method").value("TRANSFER"))
                .andExpect(jsonPath("$.data.chargedAmount").value(50_000))
                .andExpect(jsonPath("$.data.balance").value(170_000));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "{\"chargeNumber\": \"CHG-1\", \"amount\": 50000}",
                "{\"paymentKey\": \" \", \"chargeNumber\": \"CHG-1\", \"amount\": 50000}",
                "{\"paymentKey\": \"pay-key\", \"amount\": 50000}",
                "{\"paymentKey\": \"pay-key\", \"chargeNumber\": \"CHG-1\"}"
            })
    @DisplayName("승인에 필요한 값이 빠지면 400으로 응답하고 승인하지 않는다")
    void confirmInvalidBody(String body) throws Exception {
        // when
        ResultActions result = confirmCharge(body);

        // then
        result.andExpect(status().isBadRequest());
        verifyNoInteractions(depositChargeConfirmService);
    }

    @ParameterizedTest
    @CsvSource({"CHARGE_REJECTED, 400, 5002", "CHARGE_RESULT_UNKNOWN, 502, 5003"})
    @DisplayName("토스가 거절하면 400, 결과를 알 수 없으면 502로 응답한다")
    void confirmFailed(WalletErrorCode errorCode, int expectedStatus, int expectedErrNo)
            throws Exception {
        // given
        given(depositChargeConfirmService.confirm(1L, 31L, "pay-key", CHARGE_NUMBER, 50_000L))
                .willThrow(new BusinessException(errorCode));

        // when
        ResultActions result = confirmCharge(CONFIRM_BODY);

        // then
        result.andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.errNo").value(expectedErrNo))
                .andExpect(jsonPath("$.errMsg").value(errorCode.getMessage()));
    }

    @Test
    @DisplayName("승인 요청 객체를 문자열로 바꿔도 결제 키가 나오지 않는다")
    void confirmRequestHidesPaymentKey() {
        // when
        String result =
                new DepositChargeConfirmRequest("pay-key", CHARGE_NUMBER, 50_000L).toString();

        // then
        assertThat(result).contains(CHARGE_NUMBER).doesNotContain("pay-key");
    }

    private ResultActions confirmCharge(String body) throws Exception {
        return mockMvc.perform(
                post("/wallet/charges/31/confirm")
                        .header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
    }

    private ResultActions requestCharge(String body) throws Exception {
        return mockMvc.perform(
                post("/wallet/charges")
                        .header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
    }
}
