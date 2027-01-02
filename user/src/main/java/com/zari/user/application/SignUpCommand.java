package com.zari.user.application;

// toString()에 비밀번호가 나오므로 로그에 통째로 남기지 않음
public record SignUpCommand(String email, String password, String name, String phone) {}
