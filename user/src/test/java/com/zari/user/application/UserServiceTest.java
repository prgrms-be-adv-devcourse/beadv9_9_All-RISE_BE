package com.zari.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.TestcontainersConfiguration;
import com.zari.common.auth.UserRole;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.common.exception.ErrorCode;
import com.zari.user.domain.UserErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

// 동시 요청은 스레드마다 커밋돼야 확인할 수 있어서 @Transactional 대신 직접 삭제
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String PASSWORD = "password123";
    private static final String NAME = "홍길동";
    private static final String PHONE = "01012345678";
    private static final int REQUEST_COUNT = 10;

    @Autowired private UserService userService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM users");
    }

    @Test
    @DisplayName("가입하면 구매자 회원이 저장되고 비밀번호는 BCrypt 해시로 남는다")
    void signUp() {
        // when
        SignUpResult result = userService.signUp(new SignUpCommand(EMAIL, PASSWORD, NAME, PHONE));

        // then
        assertThat(result.email()).isEqualTo(EMAIL);
        assertThat(result.name()).isEqualTo(NAME);
        assertThat(result.phone()).isEqualTo(PHONE);
        assertThat(result.role()).isEqualTo(UserRole.BUYER);
        assertThat(result.termsVersion()).isEqualTo("v1.0");
        assertThat(result.termsAgreedAt()).isNotNull();
        assertThat(result.createdAt()).isNotNull();
        assertThat(result.updatedAt()).isNotNull();

        Map<String, Object> saved =
                jdbcTemplate.queryForMap("SELECT * FROM users WHERE id = ?", result.userId());
        assertThat(saved)
                .containsEntry("email", EMAIL)
                .containsEntry("name", NAME)
                .containsEntry("phone", PHONE)
                .containsEntry("role", "BUYER")
                .containsEntry("status", "ACTIVE")
                .containsEntry("terms_version", "v1.0");
        String savedPassword = (String) saved.get("password");
        assertThat(savedPassword).isNotEqualTo(PASSWORD).startsWith("$2a$");
        assertThat(passwordEncoder.matches(PASSWORD, savedPassword)).isTrue();
    }

    @Test
    @DisplayName("대소문자만 다른 이메일로 다시 가입하면 이메일 중복으로 실패한다")
    void duplicatedEmail() {
        // given
        userService.signUp(new SignUpCommand(EMAIL, PASSWORD, NAME, PHONE));
        SignUpCommand duplicated =
                new SignUpCommand("User@Example.COM", PASSWORD, NAME, "01087654321");

        // when & then
        assertThatThrownBy(() -> userService.signUp(duplicated))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.EMAIL_DUPLICATED);
        assertThat(countUsers()).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 휴대폰 번호로 다시 가입하면 휴대폰 번호 중복으로 실패한다")
    void duplicatedPhone() {
        // given
        userService.signUp(new SignUpCommand(EMAIL, PASSWORD, NAME, PHONE));
        SignUpCommand duplicated = new SignUpCommand("other@example.com", PASSWORD, NAME, PHONE);

        // when & then
        assertThatThrownBy(() -> userService.signUp(duplicated))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.PHONE_DUPLICATED);
        assertThat(countUsers()).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("longestPasswords")
    @DisplayName("비밀번호가 UTF-8로 72바이트면 가입된다")
    void longestPassword(String description, String password) {
        // when
        userService.signUp(new SignUpCommand(EMAIL, password, NAME, PHONE));

        // then
        String savedPassword =
                jdbcTemplate.queryForObject("SELECT password FROM users", String.class);
        assertThat(passwordEncoder.matches(password, savedPassword)).isTrue();
    }

    static Stream<Arguments> longestPasswords() {
        return Stream.of(
                Arguments.of("영문과 숫자 72자", "a".repeat(71) + "1"),
                Arguments.of("한글 23자와 영문, 숫자 3자", "가".repeat(23) + "ab1"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tooLongPasswords")
    @DisplayName("비밀번호가 UTF-8로 72바이트를 넘으면 실패하고 회원을 남기지 않는다")
    void tooLongPassword(String description, String password) {
        // given
        SignUpCommand command = new SignUpCommand(EMAIL, password, NAME, PHONE);

        // when & then
        assertThatThrownBy(() -> userService.signUp(command))
                .isInstanceOf(BusinessException.class)
                .hasMessage("비밀번호가 너무 길어요. 영문과 숫자로는 72자까지 쓸 수 있어요.")
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.INVALID_PARAMETER);
        assertThat(countUsers()).isZero();
    }

    static Stream<Arguments> tooLongPasswords() {
        return Stream.of(
                Arguments.of("영문과 숫자 73자", "a".repeat(72) + "1"),
                Arguments.of("한글 24자와 영문, 숫자 2자", "가".repeat(24) + "a1"));
    }

    @Test
    @DisplayName("같은 이메일로 동시에 10번 가입하면 한 명만 가입되고 나머지는 이메일 중복이다")
    void signUpOnceWhenSameEmailConcurrent() throws Exception {
        // when
        List<ErrorCode> errors =
                signUpTogether(
                        i -> new SignUpCommand(EMAIL, PASSWORD, NAME, "0101234%04d".formatted(i)));

        // then
        assertThat(errors).hasSize(REQUEST_COUNT - 1).containsOnly(UserErrorCode.EMAIL_DUPLICATED);
        assertThat(countUsers()).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 휴대폰 번호로 동시에 10번 가입하면 한 명만 가입되고 나머지는 휴대폰 번호 중복이다")
    void signUpOnceWhenSamePhoneConcurrent() throws Exception {
        // when
        List<ErrorCode> errors =
                signUpTogether(i ->
                        new SignUpCommand(
                                "user%d@example.com".formatted(i), PASSWORD, NAME, PHONE));

        // then
        assertThat(errors).hasSize(REQUEST_COUNT - 1).containsOnly(UserErrorCode.PHONE_DUPLICATED);
        assertThat(countUsers()).isEqualTo(1);
    }

    // 실패한 요청의 오류 코드만 모음. BusinessException이 아닌 오류는 future.get()에서 테스트를 실패시킴
    private List<ErrorCode> signUpTogether(IntFunction<SignUpCommand> commandOf) throws Exception {
        CountDownLatch ready = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ErrorCode>> futures = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT)) {
            for (int i = 0; i < REQUEST_COUNT; i++) {
                SignUpCommand command = commandOf.apply(i);
                futures.add(
                        executor.submit(() -> {
                            ready.countDown();
                            start.await();
                            try {
                                userService.signUp(command);
                                return null;
                            } catch (BusinessException e) {
                                return e.getErrorCode();
                            }
                        }));
            }
            ready.await();
            start.countDown();
        }

        List<ErrorCode> errors = new ArrayList<>();
        for (Future<ErrorCode> future : futures) {
            ErrorCode error = future.get(10, TimeUnit.SECONDS);
            if (error != null) {
                errors.add(error);
            }
        }
        return errors;
    }

    private int countUsers() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM users", Integer.class);
    }
}
