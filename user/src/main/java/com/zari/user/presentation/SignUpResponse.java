package com.zari.user.presentation;

import com.zari.common.auth.UserRole;
import com.zari.user.application.SignUpResult;
import java.time.LocalDateTime;

public record SignUpResponse(
        Long userId,
        String email,
        String name,
        String phoneNumber,
        UserRole role,
        String termsVersion,
        LocalDateTime termsAgreedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    static SignUpResponse from(SignUpResult result) {
        return new SignUpResponse(
                result.userId(),
                result.email(),
                result.name(),
                result.phone(),
                result.role(),
                result.termsVersion(),
                result.termsAgreedAt(),
                result.createdAt(),
                result.updatedAt());
    }
}
