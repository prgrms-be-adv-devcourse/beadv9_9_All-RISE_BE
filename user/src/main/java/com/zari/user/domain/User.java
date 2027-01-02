package com.zari.user.domain;

import com.zari.common.auth.UserRole;
import com.zari.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.Locale;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 마케팅 수신 동의, 재신청 차단, 탈퇴 시각 컬럼은 각 기능에서 추가 예정
@Entity
@Table(
        name = "users",
        uniqueConstraints = {
            // UserRepositoryAdapter가 이 이름으로 어느 값이 중복인지 구분
            @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
            @UniqueConstraint(name = "uk_users_phone", columnNames = "phone")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    private static final String TERMS_VERSION = "v1.0";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    // BCrypt 해시
    @Column(nullable = false, length = 255)
    private String password;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(nullable = false, length = 30)
    private String termsVersion;

    @Column(nullable = false)
    private LocalDateTime termsAgreedAt;

    @Column(nullable = false)
    private LocalDateTime ageConfirmedAt;

    private User(
            String email,
            String encodedPassword,
            String name,
            String phone,
            LocalDateTime agreedAt) {
        this.email = normalizeEmail(email);
        this.password = encodedPassword;
        this.name = name;
        this.phone = phone;
        this.role = UserRole.BUYER;
        this.status = UserStatus.ACTIVE;
        this.termsVersion = TERMS_VERSION;
        this.termsAgreedAt = agreedAt;
        this.ageConfirmedAt = agreedAt;
    }

    // 비밀번호는 해시한 값만 받음. 약관 동의와 만 14세 확인은 가입할 때 함께 받아서 시각이 같음
    public static User signUp(
            String email,
            String encodedPassword,
            String name,
            String phone,
            LocalDateTime agreedAt) {
        return new User(email, encodedPassword, name, phone, agreedAt);
    }

    // DB가 대소문자를 구분해서, 저장하거나 이메일로 찾을 때 모두 이 메서드로 맞춤
    public static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
