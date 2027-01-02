package com.zari.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.zari.common.auth.UserRole;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserTest {

    private static final LocalDateTime AGREED_AT = LocalDateTime.of(2027, 1, 2, 14, 0);

    @Test
    @DisplayName("가입한 회원은 정상 상태의 구매자이고 약관 버전과 두 확인 시각이 채워진다")
    void signUp() {
        // when
        User user =
                User.signUp(
                        "user@example.com", "encoded-password", "홍길동", "01012345678", AGREED_AT);

        // then
        assertThat(user.getEmail()).isEqualTo("user@example.com");
        assertThat(user.getPassword()).isEqualTo("encoded-password");
        assertThat(user.getName()).isEqualTo("홍길동");
        assertThat(user.getPhone()).isEqualTo("01012345678");
        assertThat(user.getRole()).isEqualTo(UserRole.BUYER);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getTermsVersion()).isEqualTo("v1.0");
        assertThat(user.getTermsAgreedAt()).isEqualTo(AGREED_AT);
        assertThat(user.getAgeConfirmedAt()).isEqualTo(AGREED_AT);
    }

    @Test
    @DisplayName("이메일은 소문자로 바뀐다")
    void lowerCaseEmail() {
        // when
        User user =
                User.signUp(
                        "User@Example.COM", "encoded-password", "홍길동", "01012345678", AGREED_AT);

        // then
        assertThat(user.getEmail()).isEqualTo("user@example.com");
    }
}
