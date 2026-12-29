package com.zari.common.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@ActiveProfiles("prod")
@WebMvcTest(controllers = LoginUserTest.LoginTestController.class)
@Import(LoginUserTest.LoginTestController.class)
class FakeLoginFilterTest {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("운영 프로필에서는 헤더를 보내도 로그인한 것으로 보지 않는다")
    void disabledInProd() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-login/me").header("X-User-Id", "1"));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errNo").value(501));
    }
}
