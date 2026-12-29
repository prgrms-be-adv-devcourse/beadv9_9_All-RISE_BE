package com.zari.common.auth;

/** 로그인한 회원. 토큰에 담는 값만 둔다. 이름 같은 다른 정보가 필요하면 user-api로 조회한다. */
public record AuthUser(Long userId, UserRole role) {}
