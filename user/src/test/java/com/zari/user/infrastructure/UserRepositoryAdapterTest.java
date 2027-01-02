package com.zari.user.infrastructure;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.TestcontainersConfiguration;
import com.zari.common.exception.BusinessException;
import com.zari.user.domain.User;
import com.zari.user.domain.UserErrorCode;
import com.zari.user.domain.UserRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

// 중복 확인 없이 저장해서 동시 가입 때만 지나는 유니크 제약 오류를 확인
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, UserRepositoryAdapter.class})
class UserRepositoryAdapterTest {

    @Autowired private UserRepository repository;

    @Test
    @DisplayName("이미 저장된 이메일을 저장하면 EMAIL_DUPLICATED로 바뀐다")
    void saveDuplicatedEmail() {
        // given
        repository.save(user("user@example.com", "홍길동", "01012345678"));
        User duplicated = user("user@example.com", "홍길동", "01087654321");

        // when & then
        assertThatThrownBy(() -> repository.save(duplicated))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.EMAIL_DUPLICATED);
    }

    @Test
    @DisplayName("이미 저장된 휴대폰 번호를 저장하면 PHONE_DUPLICATED로 바뀐다")
    void saveDuplicatedPhone() {
        // given
        repository.save(user("user@example.com", "홍길동", "01012345678"));
        User duplicated = user("other@example.com", "홍길동", "01012345678");

        // when & then
        assertThatThrownBy(() -> repository.save(duplicated))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.PHONE_DUPLICATED);
    }

    @Test
    @DisplayName("컬럼보다 긴 이름은 중복으로 바꾸지 않고 DB 오류를 그대로 던진다")
    void saveNameOverMaxLength() {
        // given
        User user = user("user@example.com", "가".repeat(51), "01012345678");

        // when & then
        assertThatThrownBy(() -> repository.save(user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User user(String email, String name, String phone) {
        return User.signUp(email, "encoded-password", name, phone, LocalDateTime.now());
    }
}
