package com.zari.payment.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zari.payment.application.WalletBalanceInfo;
import com.zari.payment.application.WalletService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(WalletController.class)
class WalletControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private WalletService walletService;

    @Test
    @DisplayName("로그인한 회원의 잔액, 보유 한도, 충전 가능 금액을 응답한다")
    void getBalance() throws Exception {
        // given
        given(walletService.getBalance(1L))
                .willReturn(new WalletBalanceInfo(10L, 120_000L, 1_000_000L, 880_000L));

        // when
        ResultActions result = mockMvc.perform(get("/wallet/balance").header("X-User-Id", "1"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.errNo").value(0))
                .andExpect(jsonPath("$.data.walletId").value(10))
                .andExpect(jsonPath("$.data.balance").value(120_000))
                .andExpect(jsonPath("$.data.balanceLimit").value(1_000_000))
                .andExpect(jsonPath("$.data.chargeableAmount").value(880_000));
    }

    @Test
    @DisplayName("로그인하지 않으면 401로 응답하고 지갑을 조회하지 않는다")
    void notLoggedIn() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/wallet/balance"));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errNo").value(501));
        verifyNoInteractions(walletService);
    }
}
