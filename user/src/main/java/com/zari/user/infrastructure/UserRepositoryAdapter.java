package com.zari.user.infrastructure;

import com.zari.common.exception.BusinessException;
import com.zari.user.domain.User;
import com.zari.user.domain.UserErrorCode;
import com.zari.user.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpaRepository;

    @Override
    public boolean existsByEmail(String email) {
        return jpaRepository.existsByEmail(email);
    }

    @Override
    public boolean existsByPhone(String phone) {
        return jpaRepository.existsByPhone(phone);
    }

    @Override
    public User save(User user) {
        try {
            return jpaRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw toDuplicatedError(e);
        }
    }

    // 길이 초과도 같은 예외로 와서 제약 이름이 맞을 때만 중복으로 바꿈
    private RuntimeException toDuplicatedError(DataIntegrityViolationException e) {
        if (e.getCause() instanceof ConstraintViolationException violation) {
            if ("uk_users_email".equals(violation.getConstraintName())) {
                return new BusinessException(UserErrorCode.EMAIL_DUPLICATED);
            }
            if ("uk_users_phone".equals(violation.getConstraintName())) {
                return new BusinessException(UserErrorCode.PHONE_DUPLICATED);
            }
        }
        return e;
    }
}
