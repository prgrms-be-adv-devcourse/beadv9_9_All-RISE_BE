package com.zari.user.application;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.user.domain.User;
import com.zari.user.domain.UserErrorCode;
import com.zari.user.domain.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    // BCrypt가 받는 최대 길이. 한글은 한 글자가 3바이트라 글자 수로는 막을 수 없음
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // 해시하는 동안 DB 연결을 잡지 않으려고 @Transactional 없음
    public SignUpResult signUp(SignUpCommand command) {
        validatePasswordLength(command.password());

        String email = User.normalizeEmail(command.email());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(UserErrorCode.EMAIL_DUPLICATED);
        }
        if (userRepository.existsByPhone(command.phone())) {
            throw new BusinessException(UserErrorCode.PHONE_DUPLICATED);
        }

        String encodedPassword = passwordEncoder.encode(command.password());
        User user =
                User.signUp(
                        email,
                        encodedPassword,
                        command.name(),
                        command.phone(),
                        LocalDateTime.now());
        return SignUpResult.from(userRepository.save(user));
    }

    private void validatePasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_PARAMETER, "비밀번호가 너무 길어요. 영문과 숫자로는 72자까지 쓸 수 있어요.");
        }
    }
}
