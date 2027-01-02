package com.zari.user.presentation;

import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zari.common.auth.UserRole;
import com.zari.common.exception.BusinessException;
import com.zari.user.application.SignUpCommand;
import com.zari.user.application.SignUpResult;
import com.zari.user.application.UserService;
import com.zari.user.domain.UserErrorCode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(UserController.class)
class UserControllerTest {

    private static final String EMAIL_MESSAGE = "이메일을 올바른 형식으로 입력해 주세요.";
    private static final String PASSWORD_MESSAGE = "비밀번호는 영문과 숫자를 포함해 8자 이상 입력해 주세요.";
    private static final String NAME_MESSAGE = "이름을 50자 이하로 입력해 주세요.";
    private static final String PHONE_MESSAGE = "휴대폰 번호는 010으로 시작하는 숫자 11자리로 입력해 주세요.";
    private static final String TERMS_MESSAGE = "이용약관에 동의해 주세요.";
    private static final String AGE_MESSAGE = "만 14세 이상만 가입할 수 있어요.";

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @MockitoBean private UserService userService;

    @Test
    @DisplayName("로그인하지 않고 가입하면 201로 응답하고 응답에 비밀번호가 없다")
    void signUp() throws Exception {
        // given
        given(
                        userService.signUp(
                                new SignUpCommand(
                                        "user@example.com", "password123", "홍길동", "01012345678")))
                .willReturn(signUpResult());

        // when
        ResultActions result = requestSignUp(validBody());

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.errNo").value(0))
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.email").value("user@example.com"))
                .andExpect(jsonPath("$.data.name").value("홍길동"))
                .andExpect(jsonPath("$.data.phoneNumber").value("01012345678"))
                .andExpect(jsonPath("$.data.role").value("BUYER"))
                .andExpect(jsonPath("$.data.termsVersion").value("v1.0"))
                .andExpect(jsonPath("$.data.termsAgreedAt").value("2027-01-02T14:00:00"))
                .andExpect(jsonPath("$.data.createdAt").value("2027-01-02T14:00:01"))
                .andExpect(jsonPath("$.data.updatedAt").value("2027-01-02T14:00:02"))
                .andExpect(content().string(not(containsStringIgnoringCase("password"))));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("boundaryValues")
    @DisplayName("허용하는 가장 길거나 짧은 값으로 가입할 수 있다")
    void boundaryValue(String field, String value) throws Exception {
        // given
        given(userService.signUp(any())).willReturn(signUpResult());

        // when
        ResultActions result = requestSignUp(bodyWith(field, value));

        // then
        result.andExpect(status().isCreated());
    }

    static Stream<Arguments> boundaryValues() {
        return Stream.of(
                Arguments.of("email", emailOfLength(255)),
                Arguments.of("password", "abcdefg1"),
                Arguments.of("name", "가".repeat(50)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("invalidValues")
    @DisplayName("값이 규칙에 맞지 않으면 400과 그 칸의 문구로 응답하고 가입시키지 않는다")
    void invalidValue(String field, Object value, String message) throws Exception {
        // when
        ResultActions result = requestSignUp(bodyWith(field, value));

        // then
        expectInvalid(result, message);
    }

    static Stream<Arguments> invalidValues() {
        return Stream.of(
                Arguments.of("email", "", EMAIL_MESSAGE),
                Arguments.of("email", "   ", EMAIL_MESSAGE),
                Arguments.of("email", "user", EMAIL_MESSAGE),
                Arguments.of("email", "user@", EMAIL_MESSAGE),
                Arguments.of("email", "us er@example.com", EMAIL_MESSAGE),
                Arguments.of("email", emailOfLength(256), EMAIL_MESSAGE),
                Arguments.of("password", "", PASSWORD_MESSAGE),
                Arguments.of("password", "abcdef1", PASSWORD_MESSAGE),
                Arguments.of("password", "abcdefgh", PASSWORD_MESSAGE),
                Arguments.of("password", "12345678", PASSWORD_MESSAGE),
                Arguments.of("name", "", NAME_MESSAGE),
                Arguments.of("name", "   ", NAME_MESSAGE),
                Arguments.of("name", "가".repeat(51), NAME_MESSAGE),
                Arguments.of("phoneNumber", "", PHONE_MESSAGE),
                Arguments.of("phoneNumber", "0101234567", PHONE_MESSAGE),
                Arguments.of("phoneNumber", "010123456789", PHONE_MESSAGE),
                Arguments.of("phoneNumber", "01112345678", PHONE_MESSAGE),
                Arguments.of("phoneNumber", "010-1234-5678", PHONE_MESSAGE),
                Arguments.of("termsAgreed", false, TERMS_MESSAGE),
                Arguments.of("over14Agreed", false, AGE_MESSAGE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("requiredFields")
    @DisplayName("값이 null이면 400과 그 칸의 문구로 응답하고 가입시키지 않는다")
    void nullValue(String field, String message) throws Exception {
        // when
        ResultActions result = requestSignUp(bodyWith(field, null));

        // then
        expectInvalid(result, message);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("requiredFields")
    @DisplayName("값이 빠지면 400과 그 칸의 문구로 응답하고 가입시키지 않는다")
    void missingValue(String field, String message) throws Exception {
        // given
        Map<String, Object> body = validBody();
        body.remove(field);

        // when
        ResultActions result = requestSignUp(body);

        // then
        expectInvalid(result, message);
    }

    static Stream<Arguments> requiredFields() {
        return Stream.of(
                Arguments.of("email", EMAIL_MESSAGE),
                Arguments.of("password", PASSWORD_MESSAGE),
                Arguments.of("name", NAME_MESSAGE),
                Arguments.of("phoneNumber", PHONE_MESSAGE),
                Arguments.of("termsAgreed", TERMS_MESSAGE),
                Arguments.of("over14Agreed", AGE_MESSAGE));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "EMAIL_DUPLICATED, 1001, 이미 가입된 이메일이에요.",
        "PHONE_DUPLICATED, 1002, 이미 가입된 휴대폰 번호예요."
    })
    @DisplayName("이미 가입된 이메일이나 휴대폰 번호면 409로 응답한다")
    void duplicated(UserErrorCode errorCode, int errNo, String message) throws Exception {
        // given
        given(userService.signUp(any())).willThrow(new BusinessException(errorCode));

        // when
        ResultActions result = requestSignUp(validBody());

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.errNo").value(errNo))
                .andExpect(jsonPath("$.errMsg").value(message));
    }

    private ResultActions requestSignUp(Map<String, Object> body) throws Exception {
        return mockMvc.perform(
                post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(body)));
    }

    private void expectInvalid(ResultActions result, String message) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errNo").value(11))
                .andExpect(jsonPath("$.errMsg").value(message));
        verifyNoInteractions(userService);
    }

    private static Map<String, Object> bodyWith(String field, Object value) {
        Map<String, Object> body = validBody();
        body.put(field, value);
        return body;
    }

    private static Map<String, Object> validBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "user@example.com");
        body.put("password", "password123");
        body.put("name", "홍길동");
        body.put("phoneNumber", "01012345678");
        body.put("termsAgreed", true);
        body.put("over14Agreed", true);
        return body;
    }

    // @Email이 @ 앞은 64자, 점 사이는 63자까지만 받아서 나눠 채움
    private static String emailOfLength(int length) {
        String prefix = "a".repeat(64) + "@" + "b".repeat(63) + "." + "b".repeat(63) + ".";
        String suffix = ".com";
        return prefix + "b".repeat(length - prefix.length() - suffix.length()) + suffix;
    }

    // 시각을 서로 다르게 두어 뒤바뀐 필드를 찾음
    private static SignUpResult signUpResult() {
        LocalDateTime agreedAt = LocalDateTime.of(2027, 1, 2, 14, 0);
        return new SignUpResult(
                1L,
                "user@example.com",
                "홍길동",
                "01012345678",
                UserRole.BUYER,
                "v1.0",
                agreedAt,
                agreedAt.plusSeconds(1),
                agreedAt.plusSeconds(2));
    }
}
