package com.zari.user.application;

import com.zari.common.auth.UserRole;
import com.zari.user.domain.User;
import java.time.LocalDateTime;

public record SignUpResult(
        Long userId,
        String email,
        String name,
        String phone,
        UserRole role,
        String termsVersion,
        LocalDateTime termsAgreedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    static SignUpResult from(User user) {
        return new SignUpResult(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getPhone(),
                user.getRole(),
                user.getTermsVersion(),
                user.getTermsAgreedAt(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
