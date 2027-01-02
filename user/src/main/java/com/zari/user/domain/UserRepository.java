package com.zari.user.domain;

public interface UserRepository {

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    // 이메일이나 휴대폰 번호가 이미 있으면 EMAIL_DUPLICATED, PHONE_DUPLICATED 오류
    User save(User user);
}
