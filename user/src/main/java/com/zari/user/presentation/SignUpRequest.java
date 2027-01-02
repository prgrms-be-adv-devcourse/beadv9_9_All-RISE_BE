package com.zari.user.presentation;

import com.zari.user.application.SignUpCommand;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 어느 검증이 먼저 걸릴지 정해져 있지 않아서 한 칸의 문구는 모두 같게 둠
public record SignUpRequest(
        // @Email은 빈 문자열을 통과시켜서 @NotBlank도 필요
        @NotBlank(message = EMAIL_MESSAGE)
                @Email(message = EMAIL_MESSAGE)
                @Size(max = 255, message = EMAIL_MESSAGE)
                String email,
        @NotNull(message = PASSWORD_MESSAGE)
                @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*[0-9]).{8,}$", message = PASSWORD_MESSAGE)
                String password,
        @NotBlank(message = NAME_MESSAGE) @Size(max = 50, message = NAME_MESSAGE) String name,
        @NotNull(message = PHONE_MESSAGE)
                @Pattern(regexp = "^010[0-9]{8}$", message = PHONE_MESSAGE)
                String phoneNumber,
        // @AssertTrue는 null을 통과시켜서 @NotNull도 필요
        @NotNull(message = TERMS_MESSAGE) @AssertTrue(message = TERMS_MESSAGE) Boolean termsAgreed,
        @NotNull(message = AGE_MESSAGE) @AssertTrue(message = AGE_MESSAGE) Boolean over14Agreed) {

    private static final String EMAIL_MESSAGE = "이메일을 올바른 형식으로 입력해 주세요.";
    private static final String PASSWORD_MESSAGE = "비밀번호는 영문과 숫자를 포함해 8자 이상 입력해 주세요.";
    private static final String NAME_MESSAGE = "이름을 50자 이하로 입력해 주세요.";
    private static final String PHONE_MESSAGE = "휴대폰 번호는 010으로 시작하는 숫자 11자리로 입력해 주세요.";
    private static final String TERMS_MESSAGE = "이용약관에 동의해 주세요.";
    private static final String AGE_MESSAGE = "만 14세 이상만 가입할 수 있어요.";

    SignUpCommand toCommand() {
        return new SignUpCommand(email, password, name, phoneNumber);
    }
}
