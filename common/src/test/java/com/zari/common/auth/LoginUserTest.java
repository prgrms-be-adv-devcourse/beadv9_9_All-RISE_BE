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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = LoginUserTest.LoginTestController.class)
@Import(LoginUserTest.LoginTestController.class)
class LoginUserTest {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("로그인한 회원의 ID와 권한을 받는다")
    void loginUser() throws Exception {
        // given
        MockHttpServletRequestBuilder request =
                get("/test-login/me").header("X-User-Id", "1").header("X-User-Role", "SELLER");

        // when
        ResultActions result = mockMvc.perform(request);

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.role").value("SELLER"));
    }

    @Test
    @DisplayName("권한 헤더를 생략하면 구매자로 본다")
    void defaultRole() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-login/me").header("X-User-Id", "1"));

        // then
        result.andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("BUYER"));
    }

    @Test
    @DisplayName("로그인하지 않으면 401, errNo 501로 응답한다")
    void notLoggedIn() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-login/me"));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errNo").value(501));
    }

    @Test
    @DisplayName("로그인한 회원을 받지 않는 API는 로그인하지 않아도 된다")
    void publicApi() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-login/public"));

        // then
        result.andExpect(status().isOk()).andExpect(jsonPath("$.data").value("pong"));
    }

    @Test
    @DisplayName("애너테이션을 빠뜨려도 쿼리 파라미터로 다른 회원이 될 수 없다")
    void missingAnnotation() throws Exception {
        // given
        MockHttpServletRequestBuilder request =
                get("/test-login/missing-annotation")
                        .header("X-User-Id", "1")
                        .param("userId", "99")
                        .param("role", "ADMIN");

        // when
        ResultActions result = mockMvc.perform(request);

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.role").value("BUYER"));
    }

    @Test
    @DisplayName("AuthUser가 아닌 타입에 붙이면 쿼리 파라미터로 채우지 않고 실패한다")
    void wrongType() throws Exception {
        // given
        MockHttpServletRequestBuilder request =
                get("/test-login/wrong-type").header("X-User-Id", "1").param("userId", "99");

        // when
        ResultActions result = mockMvc.perform(request);

        // then
        result.andExpect(status().isInternalServerError());
    }

    @RestController
    @RequestMapping("/test-login")
    static class LoginTestController {

        @GetMapping("/me")
        ApiResponse<AuthUser> me(@LoginUser AuthUser user) {
            return ApiResponse.ok(user);
        }

        @GetMapping("/public")
        ApiResponse<String> publicApi() {
            return ApiResponse.ok("pong");
        }

        @GetMapping("/missing-annotation")
        ApiResponse<AuthUser> missingAnnotation(AuthUser user) {
            return ApiResponse.ok(user);
        }

        @GetMapping("/wrong-type")
        ApiResponse<Long> wrongType(@LoginUser Long userId) {
            return ApiResponse.ok(userId);
        }
    }
}
