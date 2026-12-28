package com.zari.common.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zari.common.response.ApiResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 도메인이 모여 있는 app에서도 따로 불러오는 설정 없이 쓸 수 있는지 확인한다. */
@WebMvcTest(controllers = LoginUserInAppTest.SampleController.class)
@Import(LoginUserInAppTest.SampleController.class)
class LoginUserInAppTest {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("app의 컨트롤러도 로그인한 회원을 받는다")
    void loginUser() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-login").header("X-User-Id", "1"));

        // then
        result.andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(1));
    }

    @Test
    @DisplayName("app의 컨트롤러도 로그인하지 않으면 401로 응답한다")
    void notLoggedIn() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-login"));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errNo").value(501));
    }

    @RestController
    static class SampleController {

        @GetMapping("/test-login")
        ApiResponse<AuthUser> me(@LoginUser AuthUser user) {
            return ApiResponse.ok(user);
        }
    }
}
