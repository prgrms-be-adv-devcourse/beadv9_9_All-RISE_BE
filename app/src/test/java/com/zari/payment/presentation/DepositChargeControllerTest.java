package com.zari.payment.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.payment.application.DepositChargeInfo;
import com.zari.payment.application.DepositChargeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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

    @Autowired private MockMvc mockMvc;
    @MockitoBean private DepositChargeService depositChargeService;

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

    private ResultActions requestCharge(String body) throws Exception {
        return mockMvc.perform(
                post("/wallet/charges")
                        .header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
    }
}
