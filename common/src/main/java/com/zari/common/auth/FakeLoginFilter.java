package com.zari.common.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 토큰 검증이 생기기 전까지 헤더로 로그인을 흉내 낸다. {@code X-User-Id}는 회원 ID, {@code X-User-Role}은 권한이고 권한을 생략하면 구매자다.
 *
 * <p>토큰 검증을 넣을 때 프로필에서 local을 뺀다. 기본 프로필이 local이라, 배포에서 프로필을 빠뜨리면 헤더만으로 남의 계정이 된다.
 */
@Profile({"local", "test"})
@Component
class FakeLoginFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String userId = request.getHeader("X-User-Id");
        if (userId != null) {
            String role = request.getHeader("X-User-Role");
            request.setAttribute(
                    LoginUserArgumentResolver.ATTRIBUTE,
                    new AuthUser(
                            Long.valueOf(userId),
                            role == null ? UserRole.BUYER : UserRole.valueOf(role)));
        }
        chain.doFilter(request, response);
    }
}
